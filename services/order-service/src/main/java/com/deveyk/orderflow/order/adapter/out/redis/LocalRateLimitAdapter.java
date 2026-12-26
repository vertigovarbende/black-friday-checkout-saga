package com.deveyk.orderflow.order.adapter.out.redis;

import com.deveyk.orderflow.order.application.ratelimit.port.RateLimitDecision;
import com.deveyk.orderflow.order.application.ratelimit.port.RateLimitPort;
import com.deveyk.orderflow.order.config.RateLimitProperties;
import com.deveyk.orderflow.order.domain.order.model.CustomerId;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import io.github.bucket4j.TimeMeter;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

final class LocalRateLimitAdapter implements RateLimitPort {

    static final long MAXIMUM_CUSTOMERS = 100_000;

    private final Bandwidth bandwidth;
    private final TimeMeter timeMeter;
    private final Cache<CustomerId, Bucket> buckets;

    LocalRateLimitAdapter(final RateLimitProperties properties, final Clock clock) {

        this.bandwidth = Bandwidth.builder()
                .capacity(properties.capacity())
                .refillGreedy(properties.capacity(), properties.refillPeriod())
                .build();

        this.timeMeter = new ClockTimeMeter(clock);

        this.buckets = Caffeine.newBuilder()
                .maximumSize(MAXIMUM_CUSTOMERS)
                .expireAfterAccess(properties.refillPeriod())
                .build();

    }

    @Override
    public RateLimitDecision tryAcquire(final CustomerId customerId) {

        final Bucket bucket = buckets.get(customerId, ignored -> newBucket());
        final ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);

        if (probe.isConsumed()) {
            return RateLimitDecision.allow();
        }

        return RateLimitDecision.deny(Duration.ofNanos(probe.getNanosToWaitForRefill()));
    }

    private Bucket newBucket() {
        return Bucket.builder()
                .addLimit(bandwidth)
                .withCustomTimePrecision(timeMeter)
                .build();
    }

    private record ClockTimeMeter(Clock clock) implements TimeMeter {

        @Override
        public long currentTimeNanos() {
            final Instant now = clock.instant();
            return now.getEpochSecond() * 1_000_000_000L + now.getNano();
        }

        @Override
        public boolean isWallClockBased() {
            return true;
        }
    }

}
