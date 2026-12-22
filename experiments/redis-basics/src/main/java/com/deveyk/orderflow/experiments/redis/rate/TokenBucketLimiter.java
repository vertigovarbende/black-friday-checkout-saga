package com.deveyk.orderflow.experiments.redis.rate;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.util.List;

// Hash'te tokens ve ts. Geçen süre kadar jeton eklenir (kapasiteyi aşmadan), 1 jeton harcanır. Key'in ömrü kovanın
// dolma süresi: o kadar boşta kalan müşterinin kovası zaten dolu olurdu, silmek bir şey kaybettirmez (deney 9.5).
// Zaman: clock=redis → script'te TIME; clock=app → uygulamanın saati argüman olarak (deney 9.4).
@Component
class TokenBucketLimiter implements RateLimiter {

    static final String NAME = "token-bucket";

    // ARGV[1] kapasite, ARGV[2] ms başına jeton, ARGV[3] şimdi (ms; boşsa Redis'in TIME'ı).
    // Geçen süre eksi çıkarsa (ts gelecekteyse) sıfıra kırpılır. Döner: {1, 0} izin, {0, beklenecek ms} ret.
    private static final RedisScript<List> BUCKET_SCRIPT = RedisScript.of("""
            local capacity = tonumber(ARGV[1])
            local rate = tonumber(ARGV[2])
            local now
            if ARGV[3] == '' then
                local time = redis.call('TIME')
                now = tonumber(time[1]) * 1000 + math.floor(tonumber(time[2]) / 1000)
            else
                now = tonumber(ARGV[3])
            end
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

    TokenBucketLimiter(final StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public RateDecision tryAcquire(final String client, final RateSettings settings) {
        final String key = "exp:rate:" + NAME + ":" + client;
        final double tokensPerMs = (double) settings.limit() / settings.windowMs();
        final String now = RateSettings.APP_CLOCK.equals(settings.clock()) ? Long.toString(settings.appNowMs()) : "";

        final List<?> result = redis.execute(BUCKET_SCRIPT, List.of(key),
                Integer.toString(settings.limit()), Double.toString(tokensPerMs), now);
        return RateScripts.decision(result);
    }
}
