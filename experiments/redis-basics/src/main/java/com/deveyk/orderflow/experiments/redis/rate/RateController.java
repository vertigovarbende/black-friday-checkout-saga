package com.deveyk.orderflow.experiments.redis.rate;

import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Deney 9: aynı limit (varsayılan 10 sn'de 10 istek), beş yol.
@RestController
@RequestMapping("/rate")
public class RateController {

    static final String BUCKET4J_INTERVALLY = "bucket4j-intervally";
    static final String BUCKET4J_GREEDY = "bucket4j-greedy";

    private final StringRedisTemplate redis;
    private final LocalBucketLimiter intervallyLimiter = new LocalBucketLimiter(false);
    private final LocalBucketLimiter greedyLimiter = new LocalBucketLimiter(true);
    private final Map<String, RateLimiter> limiters;

    public RateController(final StringRedisTemplate redis,
                          final FixedWindowLimiter fixedWindowLimiter,
                          final SlidingLogLimiter slidingLogLimiter,
                          final TokenBucketLimiter tokenBucketLimiter) {
        this.redis = redis;
        this.limiters = Map.of(
                FixedWindowLimiter.NAME, fixedWindowLimiter,
                SlidingLogLimiter.NAME, slidingLogLimiter,
                TokenBucketLimiter.NAME, tokenBucketLimiter,
                BUCKET4J_INTERVALLY, intervallyLimiter,
                BUCKET4J_GREEDY, greedyLimiter);
    }

    // count istek, aralarında spacingMs.
    @PostMapping("/hit")
    public Map<String, Object> hit(@RequestParam final String algo,
                                   @RequestParam(defaultValue = "c") final String client,
                                   @RequestParam(defaultValue = "15") final int count,
                                   @RequestParam(defaultValue = "0") final long spacingMs,
                                   @RequestParam(defaultValue = "10") final int limit,
                                   @RequestParam(defaultValue = "10") final int windowSec,
                                   @RequestParam(defaultValue = RateSettings.REDIS_CLOCK) final String clock,
                                   @RequestParam(defaultValue = "0") final long skewMs) throws InterruptedException {

        final RateLimiter limiter = limiter(algo);
        final RateSettings settings = new RateSettings(limit, Duration.ofSeconds(windowSec), clock, skewMs);

        final long startedAt = System.currentTimeMillis();
        final List<RateDecision> decisions = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            if (i > 0 && spacingMs > 0) {
                Thread.sleep(spacingMs);
            }
            decisions.add(limiter.tryAcquire(client, settings));
        }

        final Map<String, Object> result = summary(algo, decisions);
        result.put("durationMs", System.currentTimeMillis() - startedAt);
        return result;
    }

    // Pencere sınırı (deney 9.1): bir sonraki sınırı bekler (t0), 1 istek; t0 + W - 500 ms'de limit kadar istek;
    // t0 + W + 100 ms'de limit kadar istek. Son iki patlama ~0,6 sn içinde.
    @PostMapping("/boundary")
    public Map<String, Object> boundary(@RequestParam final String algo,
                                        @RequestParam(defaultValue = "b") final String client,
                                        @RequestParam(defaultValue = "10") final int limit,
                                        @RequestParam(defaultValue = "10") final int windowSec) throws InterruptedException {

        final RateLimiter limiter = limiter(algo);
        final RateSettings settings = new RateSettings(limit, Duration.ofSeconds(windowSec), RateSettings.REDIS_CLOCK, 0);
        final long windowMs = settings.windowMs();

        final long t0 = (System.currentTimeMillis() / windowMs + 1) * windowMs;
        sleepUntil(t0);
        final RateDecision first = limiter.tryAcquire(client, settings);

        sleepUntil(t0 + windowMs - 500);
        final long burstStartedAt = System.currentTimeMillis();
        final List<RateDecision> beforeBoundary = burst(limiter, client, settings);

        sleepUntil(t0 + windowMs + 100);
        final List<RateDecision> afterBoundary = burst(limiter, client, settings);
        final long burstEndedAt = System.currentTimeMillis();

        final List<RateDecision> bursts = new ArrayList<>(beforeBoundary);
        bursts.addAll(afterBoundary);

        final Map<String, Object> result = new LinkedHashMap<>();
        result.put("algo", algo);
        result.put("firstAllowed", first.allowed());
        result.put("beforeBoundaryAllowed", countAllowed(beforeBoundary));
        result.put("afterBoundaryAllowed", countAllowed(afterBoundary));
        result.put("burstRequests", bursts.size());
        result.put("burstAllowed", countAllowed(bursts));
        result.put("burstSpanMs", burstEndedAt - burstStartedAt);
        return result;
    }

    // Deney 9.5: çok sayıda müşteri, her biri tek istek.
    @PostMapping("/clients")
    public Map<String, Object> clients(@RequestParam final String algo,
                                       @RequestParam(defaultValue = "100") final int clients,
                                       @RequestParam(defaultValue = "10") final int limit,
                                       @RequestParam(defaultValue = "10") final int windowSec) {

        final RateLimiter limiter = limiter(algo);
        final RateSettings settings = new RateSettings(limit, Duration.ofSeconds(windowSec), RateSettings.REDIS_CLOCK, 0);
        for (int i = 0; i < clients; i++) {
            limiter.tryAcquire("idle-" + i, settings);
        }
        return Map.of("algo", algo, "clients", clients);
    }

    @DeleteMapping
    public Map<String, Object> reset() {
        final List<String> keys = new ArrayList<>();
        final ScanOptions options = ScanOptions.scanOptions()
                .match("exp:rate:*")
                .count(1000)
                .build();
        try (Cursor<String> cursor = redis.scan(options)) {
            cursor.forEachRemaining(keys::add);
        }
        if (!keys.isEmpty()) {
            redis.delete(keys);
        }
        intervallyLimiter.clear();
        greedyLimiter.clear();

        return Map.of("deletedKeys", keys.size());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    Map<String, String> badRequest(final IllegalArgumentException exception) {
        return Map.of("error", exception.getMessage());
    }

    private RateLimiter limiter(final String algo) {
        final RateLimiter limiter = limiters.get(algo);
        if (limiter == null) {
            throw new IllegalArgumentException("algo must be one of " + limiters.keySet());
        }
        return limiter;
    }

    private static List<RateDecision> burst(final RateLimiter limiter, final String client, final RateSettings settings) {
        final List<RateDecision> decisions = new ArrayList<>(settings.limit());
        for (int i = 0; i < settings.limit(); i++) {
            decisions.add(limiter.tryAcquire(client, settings));
        }
        return decisions;
    }

    private static Map<String, Object> summary(final String algo, final List<RateDecision> decisions) {
        final List<Long> retryAfters = new ArrayList<>();
        Integer firstDeniedAt = null;
        for (int i = 0; i < decisions.size(); i++) {
            final RateDecision decision = decisions.get(i);
            if (decision.allowed()) {
                continue;
            }
            retryAfters.add(decision.retryAfterMs());
            if (firstDeniedAt == null) {
                firstDeniedAt = i + 1;
            }
        }

        final Map<String, Object> result = new LinkedHashMap<>();
        result.put("algo", algo);
        result.put("requests", decisions.size());
        result.put("allowed", countAllowed(decisions));
        result.put("denied", retryAfters.size());
        result.put("firstDeniedAt", firstDeniedAt);
        result.put("retryAfterMs", retryAfters);
        return result;
    }

    private static long countAllowed(final List<RateDecision> decisions) {
        return decisions.stream().filter(RateDecision::allowed).count();
    }

    private static void sleepUntil(final long epochMs) throws InterruptedException {
        final long waitMs = epochMs - System.currentTimeMillis();
        if (waitMs > 0) {
            Thread.sleep(waitMs);
        }
    }
}
