package com.deveyk.orderflow.order.adapter.out.redis;

import com.deveyk.orderflow.order.application.ratelimit.port.RateLimitDecision;
import com.deveyk.orderflow.order.application.ratelimit.port.RateLimitPort;
import com.deveyk.orderflow.order.config.RateLimitProperties;
import com.deveyk.orderflow.order.domain.order.model.CustomerId;
import com.deveyk.orderflow.shared.redis.RedisGuard;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.util.List;

@Component
class RedisRateLimitAdapter implements RateLimitPort {

    static final String USE = "rate-limit";
    static final String KEY_PREFIX = "orderflow:order:rate-limit:";
    static final String TOKEN_BUCKET_SCRIPT = "redis/rate-limit-token-bucket.lua";

    private static final RedisScript<List> TOKEN_BUCKET = RedisScript.of(new ClassPathResource(TOKEN_BUCKET_SCRIPT), List.class);

    private final StringRedisTemplate redis;
    private final RedisGuard redisGuard;
    private final RateLimitPort fallback;
    private final String capacity;
    private final String tokensPerMs;

    RedisRateLimitAdapter(final StringRedisTemplate redis,
                          final RedisGuard redisGuard,
                          final RateLimitProperties properties,
                          final Clock clock) {

        this.redis = redis;
        this.redisGuard = redisGuard;
        this.fallback = new LocalRateLimitAdapter(properties, clock);
        this.capacity = Integer.toString(properties.capacity());
        this.tokensPerMs = Double.toString((double) properties.capacity() / properties.refillPeriod().toMillis());
    }

    @Override
    public RateLimitDecision tryAcquire(final CustomerId customerId) {
        return redisGuard.call(USE, () -> acquireInRedis(customerId), () -> fallback.tryAcquire(customerId));
    }

    private RateLimitDecision acquireInRedis(final CustomerId customerId) {
        final List<?> result = redis.execute(TOKEN_BUCKET, List.of(key(customerId)), capacity, tokensPerMs);
        final long allowed = ((Number) result.get(0)).longValue();

        if (allowed == 1) {
            return RateLimitDecision.allow();
        }

        final long retryAfterMs = ((Number) result.get(1)).longValue();
        return RateLimitDecision.deny(Duration.ofMillis(retryAfterMs));
    }

    static String key(final CustomerId customerId) {
        return KEY_PREFIX + customerId.value();
    }
}
