package com.deveyk.orderflow.experiments.postgres.locking;

import com.zaxxer.hikari.HikariPoolMXBean;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

// Koşu boyunca 10 ms'de bir Hikari'ye bakar: bağlantı bekleyen thread'lerin ve kullanılan bağlantıların en yükseği.
final class PoolSampler implements AutoCloseable {

    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    private final AtomicInteger maxAwaiting = new AtomicInteger();
    private final AtomicInteger maxActive = new AtomicInteger();

    PoolSampler(final HikariPoolMXBean pool) {
        scheduler.scheduleAtFixedRate(() -> {
            maxAwaiting.accumulateAndGet(pool.getThreadsAwaitingConnection(), Math::max);
            maxActive.accumulateAndGet(pool.getActiveConnections(), Math::max);
        }, 0, 10, TimeUnit.MILLISECONDS);
    }

    int maxAwaiting() {
        return maxAwaiting.get();
    }

    int maxActive() {
        return maxActive.get();
    }

    @Override
    public void close() {
        scheduler.shutdownNow();
    }
}
