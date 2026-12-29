package com.deveyk.orderflow.experiments.postgres.locking;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.LongAdder;

// Deney 13'ün sürücüsü: ürünleri sıfırdan kurar, `requests` isteği `threads` thread'e dağıtır (her istek rastgele bir
// üründen 1 adet), sonuçları, gecikmeyi, tekrarları, havuzu ve son durumu döner.
@Component
public class LockingExperiment {

    private final StockReserver reserver;
    private final JdbcTemplate jdbc;
    private final HikariDataSource dataSource;

    public LockingExperiment(final StockReserver reserver, final JdbcTemplate jdbc, final DataSource dataSource) throws SQLException {
        this.reserver = reserver;
        this.jdbc = jdbc;
        this.dataSource = dataSource.unwrap(HikariDataSource.class);
    }

    public Map<String, Object> run(final Method method,
                                   final int threads,
                                   final int requests,
                                   final int stock,
                                   final int productCount,
                                   final int maxRetries,
                                   final int holdMs,
                                   final boolean gate) throws Exception {

        final List<UUID> productIds = setUp(productCount, stock);
        // Kapı: veritabanından önce bellekte ürün başına sayaç; Redis kapısının ön filtresi (09 §6), ağsız.
        final Map<UUID, AtomicInteger> gates = new ConcurrentHashMap<>();
        productIds.forEach(id -> gates.put(id, new AtomicInteger(stock)));

        final Map<Outcome, LongAdder> outcomes = new EnumMap<>(Outcome.class);
        Arrays.stream(Outcome.values()).forEach(outcome -> outcomes.put(outcome, new LongAdder()));
        final Map<String, LongAdder> errors = new ConcurrentHashMap<>();
        final LongAdder totalRetries = new LongAdder();
        final AtomicInteger maxRetriesSeen = new AtomicInteger();
        final long[] latencies = new long[requests];
        final AtomicInteger next = new AtomicInteger();
        final CountDownLatch start = new CountDownLatch(1);

        final long durationMs;
        final int maxAwaiting;
        final int maxActive;

        try (PoolSampler sampler = new PoolSampler(dataSource.getHikariPoolMXBean());
             ExecutorService executor = Executors.newFixedThreadPool(threads)) {

            final List<Future<?>> futures = new ArrayList<>(threads);
            for (int t = 0; t < threads; t++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    for (int i = next.getAndIncrement(); i < requests; i = next.getAndIncrement()) {
                        final UUID productId = productIds.get(ThreadLocalRandom.current().nextInt(productIds.size()));
                        final long startedAt = System.nanoTime();
                        final Attempt attempt = attempt(method, productId, holdMs, maxRetries, gate ? gates.get(productId) : null, errors);
                        latencies[i] = System.nanoTime() - startedAt;

                        outcomes.get(attempt.outcome()).increment();
                        totalRetries.add(attempt.retries());
                        maxRetriesSeen.accumulateAndGet(attempt.retries(), Math::max);
                    }
                    return null;
                }));
            }

            final long startedAt = System.nanoTime();
            start.countDown();
            for (final Future<?> future : futures) {
                future.get(10, TimeUnit.MINUTES);
            }
            durationMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt);
            maxAwaiting = sampler.maxAwaiting();
            maxActive = sampler.maxActive();
        }

        final Map<String, Object> result = new LinkedHashMap<>();
        // Locale.ROOT: Türkçe locale'de toLowerCase() "I"yı "ı" yapar (naıve).
        result.put("method", method.name().toLowerCase(Locale.ROOT));
        result.put("threads", threads);
        result.put("requests", requests);
        result.put("stockPerProduct", stock);
        result.put("products", productCount);
        result.put("maxRetries", maxRetries);
        result.put("holdMs", holdMs);
        result.put("gate", gate);
        result.put("pool", Map.of("size", dataSource.getMaximumPoolSize(),
                "timeoutMs", dataSource.getConnectionTimeout(),
                "maxAwaiting", maxAwaiting,
                "maxActive", maxActive));
        result.put("durationMs", durationMs);
        result.put("throughputPerSec", durationMs == 0 ? requests : Math.round(requests * 1000.0 / durationMs));
        result.put("outcomes", counts(outcomes));
        result.put("errors", counts(errors));
        result.put("retries", Map.of("total", totalRetries.sum(), "maxPerRequest", maxRetriesSeen.get()));
        result.put("latencyMs", latency(latencies));
        result.put("check", check());
        return result;
    }

    private Attempt attempt(final Method method,
                            final UUID productId,
                            final int holdMs,
                            final int maxRetries,
                            final AtomicInteger gate,
                            final Map<String, LongAdder> errors) {

        if (gate != null && gate.decrementAndGet() < 0) {
            return Attempt.once(Outcome.GATED);
        }

        try {
            return reserver.reserve(method, productId, holdMs, maxRetries);
        } catch (RuntimeException e) {
            errors.computeIfAbsent(NestedExceptionUtils.getMostSpecificCause(e).getClass().getSimpleName(), name -> new LongAdder()).increment();
            return Attempt.once(Outcome.ERROR);
        }
    }

    private List<UUID> setUp(final int productCount, final int stock) {
        jdbc.update("TRUNCATE exp.reservations, exp.products");

        final List<UUID> ids = new ArrayList<>(productCount);
        for (int i = 0; i < productCount; i++) {
            final UUID id = UUID.randomUUID();
            jdbc.update("INSERT INTO exp.products (id, on_hand, reserved, version) VALUES (?, ?, 0, 0)", id, stock);
            ids.add(id);
        }
        return ids;
    }

    // Son durum: reserved satır sayısına eşit değilse güncelleme kaybolmuş; satır sayısı stoğu aşıyorsa fazla satış.
    private Map<String, Object> check() {
        final Map<String, Object> stock = jdbc.queryForMap("SELECT coalesce(sum(on_hand), 0) AS on_hand, coalesce(sum(reserved), 0) AS reserved FROM exp.products");
        final long onHand = ((Number) stock.get("on_hand")).longValue();
        final long reserved = ((Number) stock.get("reserved")).longValue();
        final long reservations = jdbc.queryForObject("SELECT count(*) FROM exp.reservations", Long.class);

        final Map<String, Object> check = new LinkedHashMap<>();
        check.put("onHand", onHand);
        check.put("reserved", reserved);
        check.put("reservations", reservations);
        check.put("lostUpdates", reservations - reserved);
        check.put("oversold", Math.max(0, reservations - onHand));
        return check;
    }

    private static Map<String, Long> counts(final Map<?, LongAdder> counters) {
        final Map<String, Long> counts = new TreeMap<>();
        counters.forEach((key, counter) -> counts.put(key.toString().toLowerCase(Locale.ROOT), counter.sum()));
        return counts;
    }

    private static Map<String, Double> latency(final long[] nanos) {
        final long[] sorted = nanos.clone();
        Arrays.sort(sorted);

        final Map<String, Double> latency = new LinkedHashMap<>();
        latency.put("p50", millis(sorted, 0.50));
        latency.put("p95", millis(sorted, 0.95));
        latency.put("p99", millis(sorted, 0.99));
        latency.put("max", sorted.length == 0 ? 0.0 : round(sorted[sorted.length - 1] / 1_000_000.0));
        return latency;
    }

    private static double millis(final long[] sorted, final double quantile) {
        if (sorted.length == 0) {
            return 0.0;
        }
        final int index = (int) Math.ceil(quantile * sorted.length) - 1;
        return round(sorted[Math.max(0, index)] / 1_000_000.0);
    }

    private static double round(final double value) {
        return Math.round(value * 10) / 10.0;
    }
}
