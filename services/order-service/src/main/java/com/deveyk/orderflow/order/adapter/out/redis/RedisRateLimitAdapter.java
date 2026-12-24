package com.deveyk.orderflow.order.adapter.out.redis;

import com.deveyk.orderflow.order.application.ratelimit.port.RateLimitDecision;
import com.deveyk.orderflow.order.application.ratelimit.port.RateLimitPort;
import com.deveyk.orderflow.order.config.RateLimitProperties;
import com.deveyk.orderflow.order.domain.order.model.CustomerId;
import com.deveyk.orderflow.shared.redis.RedisGuard;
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

    private static final RedisScript<List> TOKEN_BUCKET = RedisScript.of("""
            local capacity = tonumber(ARGV[1])
            local rate = tonumber(ARGV[2])
            local time = redis.call('TIME')
            local now = tonumber(time[1]) * 1000 + math.floor(tonumber(time[2]) / 1000)
            local state = redis.call('HMGET', KEYS[1], 'tokens', 'ts')
            local tokens = tonumber(state[1])
            local ts = tonumber(state[2])
            if tokens == nil then
                tokens = capacity
                ts = now
            end
            tokens = math.min(capacity, tokens + math.max(0, now - ts) * rate)
            local allowed = 0
            local retry = 0
            if tokens >= 1 then
                tokens = tokens - 1
                allowed = 1
            else
                retry = math.ceil((1 - tokens) / rate)
            end
            redis.call('HSET', KEYS[1], 'tokens', tokens, 'ts', now)
            redis.call('PEXPIRE', KEYS[1], math.ceil(capacity / rate))
            return {allowed, retry}
            """, List.class);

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
