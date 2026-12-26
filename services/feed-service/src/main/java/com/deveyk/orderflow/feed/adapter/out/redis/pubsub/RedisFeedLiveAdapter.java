package com.deveyk.orderflow.feed.adapter.out.redis.pubsub;

import com.deveyk.orderflow.feed.adapter.out.redis.support.FeedRedisCommands;
import com.deveyk.orderflow.feed.application.feed.model.FeedEntry;
import com.deveyk.orderflow.feed.application.feed.port.FeedLivePort;
import com.deveyk.orderflow.feed.config.properties.FeedLiveProperties;
import io.lettuce.core.RedisException;
import io.lettuce.core.pubsub.RedisPubSubAdapter;
import io.lettuce.core.pubsub.StatefulRedisPubSubConnection;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;


@Slf4j
@Component
@RequiredArgsConstructor
class RedisFeedLiveAdapter implements FeedLivePort, SmartLifecycle {

    static final String CLIENT_NAME = "feed-live";
    static final String RESUBSCRIBED_COUNTER = "orderflow.feed.live.resubscribed";
    static final String UNREADABLE_COUNTER = "orderflow.feed.live.unreadable";

    private static final TypeReference<Map<String, String>> FIELDS = new TypeReference<>() {};

    private final FeedRedisCommands redis;
    private final FeedLiveProperties properties;
    private final JsonMapper jsonMapper;
    private final MeterRegistry meterRegistry;
    private final List<Consumer<FeedEntry>> listeners = new CopyOnWriteArrayList<>();
    private final AtomicInteger subscriptions = new AtomicInteger();

    private volatile StatefulRedisPubSubConnection<String, String> connection;
    private volatile boolean running;
    private Thread connector;

    @Override
    public void subscribe(final Consumer<FeedEntry> listener) {
        listeners.add(listener);
    }

    @Override
    public void start() {
        running = true;
        connector = Thread.ofVirtual().name("feed-live-subscriber").start(this::connectUntilSubscribed);
    }

    @Override
    public void stop() {
        running = false;

        if (connector != null) {
            connector.interrupt();
        }

        final StatefulRedisPubSubConnection<String, String> current = connection;
        connection = null;
        subscriptions.set(0);

        if (current != null) {
            current.close();
        }
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    boolean isSubscribed() {
        return subscriptions.get() > 0;
    }

    private void connectUntilSubscribed() {
        boolean warned = false;

        while (running && connection == null) {
            try {
                keepIfRunning(connect());
            } catch (final RedisException e) {
                if (!warned) {
                    log.warn("Feed live channel not subscribed, Redis unavailable channel={}: retrying every {}", properties.channel(), properties.retryInterval());
                    warned = true;
                }
                sleep(properties.retryInterval());
            }
        }
    }

    // Bağlantı kurulurken stop() geldiyse açılan bağlantı tutulmaz.
    private void keepIfRunning(final StatefulRedisPubSubConnection<String, String> opened) {

        if (!running) {
            opened.close();
            return;
        }

        connection = opened;
    }

    private StatefulRedisPubSubConnection<String, String> connect() {

        final StatefulRedisPubSubConnection<String, String> opened = redis.connectPubSub();
        opened.addListener(new ChannelListener());

        try {
            opened.sync().clientSetname(CLIENT_NAME);
            opened.sync().subscribe(properties.channel());
        } catch (final RedisException e) {
            opened.close();
            throw e;
        }

        return opened;
    }

    private void dispatch(final String message) {

        final FeedEntry entry = parse(message);

        if (entry == null) {
            return;
        }

        for (final Consumer<FeedEntry> listener : listeners) {
            try {
                listener.accept(entry);
            } catch (final RuntimeException e) {
                log.warn("Feed live listener failed entryId={}", entry.entryId().value(), e);
            }
        }
    }

    private FeedEntry parse(final String message) {
        try {
            return LiveMessageToFeedEntryMapper.toEntry(jsonMapper.readValue(message, FIELDS));
        } catch (final RuntimeException e) {
            meterRegistry.counter(UNREADABLE_COUNTER).increment();
            log.debug("Unreadable feed live message skipped", e);
            return null;
        }
    }

    private void sleep(final Duration duration) {
        try {
            Thread.sleep(duration);
        } catch (final InterruptedException e) {
            Thread.currentThread().interrupt();
            running = false;
        }
    }

    private final class ChannelListener extends RedisPubSubAdapter<String, String> {

        @Override
        public void subscribed(final String channel, final long count) {

            if (subscriptions.incrementAndGet() == 1) {
                log.info("Feed live channel subscribed channel={}", channel);
                return;
            }

            meterRegistry.counter(RESUBSCRIBED_COUNTER).increment();
            log.info("Feed live channel resubscribed channel={}: messages published while disconnected are lost", channel);
        }

        @Override
        public void message(final String channel, final String message) {
            dispatch(message);
        }

    }
}
