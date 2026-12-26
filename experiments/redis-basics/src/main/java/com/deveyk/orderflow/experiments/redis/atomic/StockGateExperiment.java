package com.deveyk.orderflow.experiments.redis.atomic;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

// Deney 7.3–7.4: stok kapısından eşzamanlı alma, üç yolla.
@Component
public class StockGateExperiment {

    static final String KEY = "exp:atomic:stock";

    static final String DECR = "decr";
    static final String DECR_INCR = "decr-incr";
    static final String LUA = "lua";

    private static final Set<String> MODES = Set.of(DECR, DECR_INCR, LUA);

    // Değer 0'dan büyükse azaltır ve yeni değeri döner; değilse -1 (ret). Değer hiç eksiye inmez.
    private static final RedisScript<Long> TAKE_SCRIPT = RedisScript.of("""
            local current = tonumber(redis.call('GET', KEYS[1]) or '0')
            if current > 0 then
                return redis.call('DECR', KEYS[1])
            end
            return -1
            """, Long.class);

    private final StringRedisTemplate redis;

    public StockGateExperiment(final StringRedisTemplate redis) {
        this.redis = redis;
    }

    public Map<String, Object> open(final int quantity) {
        redis.opsForValue().set(KEY, Integer.toString(quantity));
        return Map.of("key", KEY, "quantity", quantity);
    }

    // fault > 0: decr-incr'da her fault'uncu retten sonra INCR'dan önce "çöker" (INCR yapılmaz, faults sayılır)
    public Map<String, Object> take(final String mode, final int threads, final int requests, final int fault) throws Exception {
        if (!MODES.contains(mode)) {
            throw new IllegalArgumentException("mode must be one of " + MODES);
        }

        final AtomicInteger issued = new AtomicInteger();
        final AtomicInteger accepted = new AtomicInteger();
        final AtomicInteger rejected = new AtomicInteger();
        final AtomicInteger faults = new AtomicInteger();
        final AtomicLong minSeen = new AtomicLong(Long.MAX_VALUE);

        final int perThread = (requests + threads - 1) / threads;
        final long durationMs = ParallelRun.run(threads, perThread, () -> {
            if (issued.incrementAndGet() > requests) {
                return;
            }

            final long value = takeOnce(mode);
            // lua'nın -1'i kapının değeri değil, ret işareti
            if (!LUA.equals(mode) || value >= 0) {
                minSeen.accumulateAndGet(value, Math::min);
            }

            if (value >= 0) {
                accepted.incrementAndGet();
                return;
            }

            final int rejectNo = rejected.incrementAndGet();
            if (!DECR_INCR.equals(mode)) {
                return;
            }
            if (fault > 0 && rejectNo % fault == 0) {
                faults.incrementAndGet();
                return;
            }
            redis.opsForValue().increment(KEY);
        });

        final Map<String, Object> result = new LinkedHashMap<>();
        result.put("mode", mode);
        result.put("requests", requests);
        result.put("accepted", accepted.get());
        result.put("rejected", rejected.get());
        if (fault > 0) {
            result.put("faults", faults.get());
        }
        result.put("finalValue", redis.opsForValue().get(KEY));
        result.put("minSeen", minSeen.get() == Long.MAX_VALUE ? null : minSeen.get());
        result.put("durationMs", durationMs);

        return result;
    }

    // DECR'ın döndürdüğü yeni değer; lua'da ret -1
    private long takeOnce(final String mode) {
        if (LUA.equals(mode)) {
            return redis.execute(TAKE_SCRIPT, List.of(KEY));
        }
        return redis.opsForValue().decrement(KEY);
    }
}
