package com.deveyk.orderflow.feed.adapter.in.web.sse;

import com.deveyk.orderflow.feed.application.feed.model.FeedEntry;
import com.deveyk.orderflow.feed.application.feed.port.FeedHistoryPort;
import com.deveyk.orderflow.feed.application.feed.port.FeedLivePort;
import com.deveyk.orderflow.feed.config.properties.FeedSseProperties;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEntryId;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

// Açık SSE bağlantıları. Canlı olay Lettuce'un thread'inde gelir ve sadece kuyruklara bırakılır.
@Slf4j
@Component
public class FeedSseConnectionRegistry implements SmartLifecycle {

    static final String CONNECTIONS_GAUGE = "orderflow.feed.sse.connections";
    static final String DROPPED_COUNTER = "orderflow.feed.sse.dropped";
    static final String EVICTED_COUNTER = "orderflow.feed.sse.evicted";
    static final String REPLAYED_COUNTER = "orderflow.feed.sse.replayed";

    private final Set<FeedSseConnection> connections = ConcurrentHashMap.newKeySet();
    private final FeedHistoryPort feedHistoryPort;
    private final FeedSseProperties properties;
    private final Counter dropped;
    private final Counter evicted;
    private final Counter replayed;

    private volatile boolean running;

    FeedSseConnectionRegistry(final FeedLivePort feedLivePort,
                       final FeedHistoryPort feedHistoryPort,
                       final FeedSseProperties properties,
                       final MeterRegistry meterRegistry) {

        this.feedHistoryPort = feedHistoryPort;
        this.properties = properties;
        this.dropped = meterRegistry.counter(DROPPED_COUNTER);
        this.evicted = meterRegistry.counter(EVICTED_COUNTER);
        this.replayed = meterRegistry.counter(REPLAYED_COUNTER);
        meterRegistry.gauge(CONNECTIONS_GAUGE, connections, Set::size);
        feedLivePort.subscribe(this::dispatch);

    }

    @Override
    public void start() {
        running = true;
    }

    @Override
    public void stop() {
        running = false;
        closeAll();
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    public SseEmitter connect(final FeedEntryId lastEventId) {

        final SseEmitter emitter = new SseEmitter(properties.timeout().toMillis());
        final FeedSseConnection connection = new FeedSseConnection(new SseEmitterSink(emitter), lastEventId, properties, dropped, connections::remove);
        connections.add(connection);

        emitter.onCompletion(connection::close);
        emitter.onTimeout(connection::close);
        emitter.onError(error -> connection.close());

        connection.start(() -> replay(lastEventId));
        return emitter;
    }

    void closeAll() {
        connections.forEach(FeedSseConnection::close);
    }

    int size() {
        return connections.size();
    }

    private List<FeedEntry> replay(final FeedEntryId lastEventId) {
        try {

            final List<FeedEntry> entries = history(lastEventId);
            replayed.increment(entries.size());
            return entries;

        } catch (final RuntimeException e) {
            log.warn("Feed replay failed lastEventId={}: continuing with live events only", lastEventId != null ? lastEventId.value() : "none", e);
            return List.of();
        }
    }

    // İlk bağlantıda son kayıtlar (panel boş açılmasın), yeniden bağlanmada Last-Event-ID'den sonrakiler.
    private List<FeedEntry> history(final FeedEntryId lastEventId) {

        if (lastEventId != null) {
            return feedHistoryPort.latestAfter(lastEventId, properties.replayLimit());
        }

        if (properties.initialLimit() == 0) {
            return List.of();
        }

        return feedHistoryPort.latest(properties.initialLimit());
    }

    private void dispatch(final FeedEntry entry) {
        for (final FeedSseConnection connection : connections) {
            if (!connection.offer(entry)) {
                evicted.increment();
                log.warn("Feed SSE connection closed, client too slow: the browser reconnects with Last-Event-ID");
                connection.close();
            }
        }
    }
}
