package com.deveyk.orderflow.experiments.redis.atomic;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

// Bir işi `threads` thread'e bölüp aynı anda başlatır; her thread `timesPerThread` kez çalıştırır. Süreyi ms döner.
final class ParallelRun {

    private ParallelRun() {
    }

    static long run(final int threads, final int timesPerThread, final Runnable task) throws Exception {
        final CountDownLatch start = new CountDownLatch(1);
        final List<Future<?>> futures = new ArrayList<>(threads);

        try (ExecutorService executor = Executors.newFixedThreadPool(threads)) {
            for (int t = 0; t < threads; t++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    for (int i = 0; i < timesPerThread; i++) {
                        task.run();
                    }
                    return null;
                }));
            }

            final long startedAt = System.nanoTime();
            start.countDown();
            for (final Future<?> future : futures) {
                future.get(5, TimeUnit.MINUTES);
            }
            return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt);
        }
    }
}
