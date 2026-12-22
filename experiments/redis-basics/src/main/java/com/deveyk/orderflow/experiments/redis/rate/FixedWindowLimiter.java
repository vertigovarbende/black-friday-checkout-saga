package com.deveyk.orderflow.experiments.redis.rate;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.util.List;

// Pencere başına bir sayaç. Pencere no = uygulamanın saati / pencere süresi; key pencereyle birlikte ölür.
// Retler de sayacı artırır; sayaç pencerenin sonunda key'le birlikte gider.
@Component
class FixedWindowLimiter implements RateLimiter {

    static final String NAME = "fixed";

    private static final RedisScript<Long> COUNT_SCRIPT = RedisScript.of("""
            local count = redis.call('INCR', KEYS[1])
            if count == 1 then
                redis.call('PEXPIRE', KEYS[1], ARGV[1])
            end
            return count
            """, Long.class);

    private final StringRedisTemplate redis;

    FixedWindowLimiter(final StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public RateDecision tryAcquire(final String client, final RateSettings settings) {
        final long now = settings.appNowMs();
        final long windowNo = now / settings.windowMs();
        final String key = "exp:rate:" + NAME + ":" + client + ":" + windowNo;

        final long count = redis.execute(COUNT_SCRIPT, List.of(key), Long.toString(settings.windowMs()));
        if (count <= settings.limit()) {
            return RateDecision.allow();
        }

        final long windowEnd = (windowNo + 1) * settings.windowMs();
        return RateDecision.deny(windowEnd - now);
    }
}
