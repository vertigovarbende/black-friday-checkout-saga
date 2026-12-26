package com.deveyk.orderflow.feed.adapter.in.web.sse;

import com.deveyk.orderflow.feed.application.feed.model.FeedEntry;
import com.deveyk.orderflow.feed.config.properties.FeedSseProperties;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEntryId;
import io.micrometer.core.instrument.Counter;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Supplier;

@Slf4j
final class FeedSseConnection {

    static final String CONNECTED = "connected";
    static final String HEARTBEAT = "heartbeat";

    private final FeedSseSink sink;
    private final FeedEntryId lastEventId;
    private final BlockingQueue<FeedEntry> queue;
    private final Duration heartbeat;
    private final int maxConsecutiveDrops;
    private final Counter dropped;
    private final Consumer<FeedSseConnection> onClose;

    private final AtomicInteger consecutiveDrops = new AtomicInteger();
    private final AtomicBoolean closed = new AtomicBoolean();

    private volatile Thread sender;

    FeedSseConnection(final FeedSseSink sink,
                      final FeedEntryId lastEventId,
                      final FeedSseProperties properties,
                      final Counter dropped,
                      final Consumer<FeedSseConnection> onClose) {

        this.sink = sink;
        this.lastEventId = lastEventId;
        this.queue = new ArrayBlockingQueue<>(properties.queueCapacity());
        this.heartbeat = properties.heartbeat();
        this.maxConsecutiveDrops = properties.maxConsecutiveDrops();
        this.dropped = dropped;
        this.onClose = onClose;

    }

    void start(final Supplier<List<FeedEntry>> replay) {
        sender = Thread.ofVirtual().name("feed-sse-sender").start(() -> run(replay));
    }

    boolean offer(final FeedEntry entry) {

        if (closed.get()) {
            return true;
        }

        if (queue.offer(entry)) {
            consecutiveDrops.set(0);
            return true;
        }

        dropped.increment();
        return consecutiveDrops.incrementAndGet() < maxConsecutiveDrops;
    }

    void close() {

        if (!closed.compareAndSet(false, true)) {
            return;
        }

        if (sender != null && sender != Thread.currentThread()) {
            sender.interrupt();
        }

        sink.close();
        onClose.accept(this);
    }

    private void run(final Supplier<List<FeedEntry>> replay) {
        try {
            sink.comment(CONNECTED);
            FeedEntryId replayedUpTo = lastEventId;

            for (final FeedEntry entry : replay.get()) {
                sink.send(entry);
                replayedUpTo = entry.entryId();
            }

            while (!closed.get()) {
                final FeedEntry next = queue.poll(heartbeat.toMillis(), TimeUnit.MILLISECONDS);

                if (next == null) {
                    sink.comment(HEARTBEAT);
                    continue;
                }

                if (replayedUpTo == null || next.entryId().isAfter(replayedUpTo)) {
                    sink.send(next);
                }
            }
        } catch (final IOException e) {
            log.debug("Feed SSE client gone", e);
        } catch (final InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            close();
        }
    }
}
