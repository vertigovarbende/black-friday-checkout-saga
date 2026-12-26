package com.deveyk.orderflow.feed.adapter.in.scheduling;

import com.deveyk.orderflow.feed.application.feed.model.FeedDelivery;
import com.deveyk.orderflow.feed.application.feed.model.FeedEntry;
import com.deveyk.orderflow.feed.application.feed.port.FeedStreamConsumerPort;
import com.deveyk.orderflow.feed.application.feed.usecase.BroadcastFeedEventUseCase;
import com.deveyk.orderflow.feed.config.properties.FeedConsumerProperties;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEntryId;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import com.deveyk.orderflow.shared.observability.MdcKeys;
import com.deveyk.orderflow.shared.redis.exception.RedisUnavailableException;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

@Slf4j
@Component
class FeedStreamConsumer implements SmartLifecycle {

    static final String CONSUMER = "feed-service.stream";

    private final FeedStreamConsumerPort feedStreamConsumerPort;
    private final UseCaseHandler<FeedEntryId, BroadcastFeedEventUseCase> broadcastFeedEventUseCaseHandler;
    private final FeedConsumerProperties properties;

    private Thread thread;
    private Duration backoff;
    private boolean unavailable;
    private volatile boolean running;

    FeedStreamConsumer(final FeedStreamConsumerPort feedStreamConsumerPort,
                       final UseCaseHandler<FeedEntryId, BroadcastFeedEventUseCase> broadcastFeedEventUseCaseHandler,
                       final FeedConsumerProperties properties) {

        this.feedStreamConsumerPort = feedStreamConsumerPort;
        this.broadcastFeedEventUseCaseHandler = broadcastFeedEventUseCaseHandler;
        this.properties = properties;

    }

    @Override
    public void start() {

        if (!properties.enabled()) {
            return;
        }

        running = true;
        backoff = properties.retryBackoff();
        thread = Thread.ofVirtual().name("feed-stream-consumer").start(this::loop);
        log.info("Feed stream consumer started name={}", properties.name());

    }

    @Override
    public void stop() {
        running = false;

        if (thread == null) {
            return;
        }

        thread.interrupt();

        try {
            thread.join(properties.block().plusSeconds(1));
        } catch (final InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    int pollOnce() {

        final List<FeedDelivery> deliveries = feedStreamConsumerPort.poll();
        deliveries.forEach(this::process);
        return deliveries.size();

    }

    private void loop() {
        while (running) {
            try {
                pollOnce();
                onPolled();
            } catch (final RedisUnavailableException e) {
                onRedisUnavailable();
            } catch (final RuntimeException e) {
                onPollFailed(e);
            }
        }
    }

    private void onPolled() {

        backoff = properties.retryBackoff();

        if (!unavailable) {
            return;
        }

        unavailable = false;
        log.info("Feed stream consumer resumed");
    }

    private void onRedisUnavailable() {

        if (!unavailable) {
            unavailable = true;
            log.warn("Feed stream consumer paused, Redis unavailable: retrying with backoff");
        }

        sleep(backoff);
        backoff = min(backoff.multipliedBy(2), properties.maxRetryBackoff());
    }

    private void onPollFailed(final RuntimeException e) {

        if (!running) {
            return;
        }

        log.error("Feed stream poll failed", e);
        sleep(backoff);
    }

    private void process(final FeedDelivery delivery) {

        final FeedEntry entry = delivery.entry();

        MDC.put(MdcKeys.CONSUMER, CONSUMER);
        MDC.put(MdcKeys.EVENT_ID, entry.event().getEventId().toString());
        MDC.put(MdcKeys.AGGREGATE_ID, entry.event().getOrderId().toString());

        try {
            if (delivery.previousDeliveries() >= properties.maxDeliveries()) {
                deadLetter(delivery);
                return;
            }

            broadcast(entry);
        } catch (final RedisUnavailableException e) {
            throw e;
        } catch (final RuntimeException e) {
            log.warn("Feed event broadcast failed, left pending entryId={} previousDeliveries={}", entry.entryId().value(), delivery.previousDeliveries(), e);
        } finally {
            MDC.remove(MdcKeys.CONSUMER);
            MDC.remove(MdcKeys.EVENT_ID);
            MDC.remove(MdcKeys.AGGREGATE_ID);
        }
    }

    private void deadLetter(final FeedDelivery delivery) {
        feedStreamConsumerPort.deadLetter(delivery);
        log.warn("Feed event moved to dead stream entryId={} previousDeliveries={}", delivery.entry().entryId().value(), delivery.previousDeliveries());
    }

    private void broadcast(final FeedEntry entry) {
        broadcastFeedEventUseCaseHandler.handle(new BroadcastFeedEventUseCase(entry));
        feedStreamConsumerPort.acknowledge(entry.entryId());
    }

    private void sleep(final Duration duration) {
        try {
            Thread.sleep(duration);
        } catch (final InterruptedException e) {
            Thread.currentThread().interrupt();
            running = false;
        }
    }

    private static Duration min(final Duration a, final Duration b) {
        return a.compareTo(b) <= 0 ? a : b;
    }
}
