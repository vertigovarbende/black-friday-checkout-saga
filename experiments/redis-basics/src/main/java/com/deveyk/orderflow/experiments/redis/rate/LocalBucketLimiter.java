package com.deveyk.orderflow.experiments.redis.rate;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

// Uygulamanın belleğinde Bucket4j: her instance'ın kendi kovası (deney 9.6). greedy=false ays-be'nin ayarı
// (refillIntervally: pencere sonunda kova bir anda dolar), greedy=true gerçek token bucket (jetonlar sürekli dolar).
class LocalBucketLimiter implements RateLimiter {

    private final boolean greedy;
    private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();

    LocalBucketLimiter(final boolean greedy) {
        this.greedy = greedy;
    }

    @Override
    public RateDecision tryAcquire(final String client, final RateSettings settings) {
        final String key = client + ":" + settings.limit() + ":" + settings.windowMs();
        final Bucket bucket = buckets.computeIfAbsent(key, ignored -> newBucket(settings));

        final ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);
        if (probe.isConsumed()) {
            return RateDecision.allow();
        }
        return RateDecision.deny(TimeUnit.NANOSECONDS.toMillis(probe.getNanosToWaitForRefill()));
    }

    void clear() {
        buckets.clear();
    }

    private Bucket newBucket(final RateSettings settings) {
        return Bucket.builder()
                .addLimit(bandwidth(settings))
                .build();
    }

    private Bandwidth bandwidth(final RateSettings settings) {
        if (greedy) {
            return Bandwidth.builder()
                    .capacity(settings.limit())
                    .refillGreedy(settings.limit(), settings.window())
                    .build();
        }
        return Bandwidth.builder()
                .capacity(settings.limit())
                .refillIntervally(settings.limit(), settings.window())
                .build();
    }
}
