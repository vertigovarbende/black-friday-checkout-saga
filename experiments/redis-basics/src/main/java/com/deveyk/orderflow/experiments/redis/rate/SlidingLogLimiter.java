package com.deveyk.orderflow.experiments.redis.rate;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

// Her isteğin zamanı bir sorted set'te (skor = ms). Pencereden eskiler silinir, kalanlar sayılır. Zaman Redis'ten (TIME):
// bütün instance'lar aynı saati görür. Bedeli: müşteri başına limit kadar eleman (deney 9.3).
@Component
class SlidingLogLimiter implements RateLimiter {

    static final String NAME = "sliding-log";

    // ARGV[1] pencere ms, ARGV[2] limit, ARGV[3] tekil üye. Döner: {1, 0} izin, {0, beklenecek ms} ret.
    private static final RedisScript<List> LOG_SCRIPT = RedisScript.of("""
            local time = redis.call('TIME')
            local now = tonumber(time[1]) * 1000 + math.floor(tonumber(time[2]) / 1000)
            local window = tonumber(ARGV[1])
            redis.call('ZREMRANGEBYSCORE', KEYS[1], '-inf', now - window)
            if redis.call('ZCARD', KEYS[1]) < tonumber(ARGV[2]) then
                redis.call('ZADD', KEYS[1], now, ARGV[3])
                redis.call('PEXPIRE', KEYS[1], window)
                return {1, 0}
            end
            local oldest = redis.call('ZRANGE', KEYS[1], 0, 0, 'WITHSCORES')
            return {0, tonumber(oldest[2]) + window - now}
            """, List.class);

    private final StringRedisTemplate redis;

    SlidingLogLimiter(final StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public RateDecision tryAcquire(final String client, final RateSettings settings) {
        final String key = "exp:rate:" + NAME + ":" + client;
        final List<?> result = redis.execute(LOG_SCRIPT, List.of(key),
                Long.toString(settings.windowMs()), Integer.toString(settings.limit()), UUID.randomUUID().toString());
        return RateScripts.decision(result);
    }
}
