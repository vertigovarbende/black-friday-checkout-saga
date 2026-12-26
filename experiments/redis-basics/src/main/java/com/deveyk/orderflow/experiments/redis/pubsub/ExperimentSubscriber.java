package com.deveyk.orderflow.experiments.redis.pubsub;

import io.lettuce.core.RedisClient;
import io.lettuce.core.RedisURI;
import io.lettuce.core.pubsub.RedisPubSubAdapter;
import io.lettuce.core.pubsub.StatefulRedisPubSubConnection;
import io.lettuce.core.resource.ClientResources;
import io.lettuce.core.resource.DefaultClientResources;
import io.lettuce.core.resource.Delay;

import java.time.Duration;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

// Deney 11'in abonesi. Kendi Lettuce istemcisi ve tek I/O thread'i var: uygulamanın Redis bağlantısından ayrı,
// yavaşlığı sadece kendini etkiler. Redis'te CLIENT LIST'te exp-sub-<ad> olarak görünür.
// inline: listener Lettuce'un I/O thread'inde bekler; o sürede soket okunmaz, birikme Redis'in çıkış tamponunda.
// queue: listener mesajı sınırsız bir kuyruğa bırakır, ayrı bir thread bekleyerek işler; birikme JVM'de.
final class ExperimentSubscriber implements AutoCloseable {

    static final String CLIENT_NAME_PREFIX = "exp-sub-";
    static final String INLINE = "inline";
    static final String QUEUE = "queue";

    // Lettuce'un varsayılanı (üstel, ilk deneme hemen) kopukluğu görünmez kılar; sabit 500 ms boşluk ölçülebilir.
    private static final Duration RECONNECT_DELAY = Duration.ofMillis(500);
    private static final int MAX_GAPS = 5;

    private final String name;
    private final String mode;
    private final long delayMs;
    private final ClientResources resources;
    private final RedisClient client;
    private final StatefulRedisPubSubConnection<String, String> connection;
    private final BlockingQueue<String> queue = new LinkedBlockingQueue<>();
    private final AtomicInteger maxQueued = new AtomicInteger();
    private final AtomicInteger subscribedEvents = new AtomicInteger();
    private final Thread worker;
    private RunStats run;

    ExperimentSubscriber(final String name, final String mode, final long delayMs,
                         final String host, final int port, final String channel) {
        this.name = name;
        this.mode = mode;
        this.delayMs = delayMs;
        this.resources = DefaultClientResources.builder()
                .ioThreadPoolSize(1)
                .computationThreadPoolSize(1)
                .reconnectDelay(Delay.constant(RECONNECT_DELAY))
                .build();
        this.client = RedisClient.create(resources, RedisURI.builder()
                .withHost(host)
                .withPort(port)
                .withClientName(CLIENT_NAME_PREFIX + name)
                .build());
        this.connection = client.connectPubSub();
        this.connection.addListener(new RedisPubSubAdapter<>() {
            @Override
            public void message(final String ch, final String message) {
                onMessage(message);
            }

            @Override
            public void subscribed(final String ch, final long count) {
                subscribedEvents.incrementAndGet();
            }
        });
        this.worker = QUEUE.equals(mode)
                ? Thread.ofPlatform().name("exp-sub-worker-" + name).daemon().start(this::drain)
                : null;
        this.connection.sync().subscribe(channel);
    }

    String name() {
        return name;
    }

    synchronized Map<String, Object> snapshot() {
        final Map<String, Object> result = new LinkedHashMap<>();
        result.put("name", name);
        result.put("mode", mode);
        result.put("delayMs", delayMs);
        result.put("subscribedEvents", subscribedEvents.get());
        if (run == null) {
            result.put("runId", null);
            result.put("received", 0);
        } else {
            result.put("runId", run.runId);
            result.put("total", run.total);
            result.put("received", run.received);
            result.put("processed", run.processed);
            result.put("missing", run.total - run.seen.cardinality());
            result.put("gaps", run.gaps());
            result.put("duplicates", run.duplicates);
        }
        if (QUEUE.equals(mode)) {
            result.put("queued", queue.size());
            result.put("maxQueued", maxQueued.get());
        }
        return result;
    }

    @Override
    public void close() {
        if (worker != null) {
            worker.interrupt();
        }
        connection.close();
        client.shutdown(Duration.ZERO, Duration.ofSeconds(2));
        resources.shutdown(0, 2, TimeUnit.SECONDS);
    }

    private void onMessage(final String message) {
        received(message);
        if (QUEUE.equals(mode)) {
            queue.add(message);
            maxQueued.accumulateAndGet(queue.size(), Math::max);
            return;
        }
        pause();
        processed(message);
    }

    private void drain() {
        while (!Thread.currentThread().isInterrupted()) {
            try {
                final String message = queue.take();
                Thread.sleep(delayMs);
                processed(message);
            } catch (final InterruptedException e) {
                return;
            }
        }
    }

    private synchronized void received(final String message) {
        final Message parsed = Message.parse(message);
        if (run == null || !run.runId.equals(parsed.runId())) {
            run = new RunStats(parsed.runId(), parsed.total());
        }
        if (run.seen.get(parsed.seq())) {
            run.duplicates++;
        }
        run.seen.set(parsed.seq());
        run.received++;
    }

    private synchronized void processed(final String message) {
        final Message parsed = Message.parse(message);
        if (run != null && run.runId.equals(parsed.runId())) {
            run.processed++;
        }
    }

    private void pause() {
        if (delayMs <= 0) {
            return;
        }
        try {
            Thread.sleep(delayMs);
        } catch (final InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // Mesaj: <runId>|<seq>|<total>|<dolgu>
    record Message(String runId, int seq, int total) {

        static String format(final String runId, final int seq, final int total, final String padding) {
            return runId + "|" + seq + "|" + total + "|" + padding;
        }

        static Message parse(final String message) {
            final String[] parts = message.split("\\|", 4);
            return new Message(parts[0], Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
        }
    }

    private static final class RunStats {

        private final String runId;
        private final int total;
        private final BitSet seen;
        private int received;
        private int processed;
        private int duplicates;

        private RunStats(final String runId, final int total) {
            this.runId = runId;
            this.total = total;
            this.seen = new BitSet(total);
        }

        // Gelmeyen seq aralıkları ("100-147"), en fazla 5 tane.
        private List<String> gaps() {
            final List<String> gaps = new ArrayList<>();
            int from = seen.nextClearBit(0);
            while (from < total && gaps.size() < MAX_GAPS) {
                final int next = seen.nextSetBit(from);
                final int to = (next < 0 ? total : next) - 1;
                gaps.add(from == to ? Integer.toString(from) : from + "-" + to);
                from = seen.nextClearBit(to + 1);
            }
            return gaps;
        }
    }
}
