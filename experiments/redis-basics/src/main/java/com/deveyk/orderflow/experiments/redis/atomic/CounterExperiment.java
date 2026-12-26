package com.deveyk.orderflow.experiments.redis.atomic;

import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.data.redis.core.SessionCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

// Deney 7.1–7.2: aynı sayacı eşzamanlı thread'ler dört farklı yolla artırır.
@Component
public class CounterExperiment {

    static final String KEY = "exp:atomic:counter";

    static final String GET_SET = "get-set";
    static final String INCR = "incr";
    static final String WATCH = "watch";
    static final String LUA = "lua";

    private static final Set<String> MODES = Set.of(GET_SET, INCR, WATCH, LUA);

    // get-set'in aynı mantığı; Redis script'i bölmeden koşturur
    private static final RedisScript<Long> INCREMENT_SCRIPT = RedisScript.of("""
            local next = (tonumber(redis.call('GET', KEYS[1])) or 0) + 1
            redis.call('SET', KEYS[1], next)
            return next
            """, Long.class);

    private final StringRedisTemplate redis;

    public CounterExperiment(final StringRedisTemplate redis) {
        this.redis = redis;
    }

    public void reset() {
        redis.delete(KEY);
    }

    public Map<String, Object> increment(final String mode, final int threads, final int times) throws Exception {
        if (!MODES.contains(mode)) {
            throw new IllegalArgumentException("mode must be one of " + MODES);
        }

        final AtomicLong retries = new AtomicLong();
        final long durationMs = ParallelRun.run(threads, times, () -> incrementOnce(mode, retries));

        final long expected = (long) threads * times;
        final long actual = currentValue();

        final Map<String, Object> result = new LinkedHashMap<>();
        result.put("mode", mode);
        result.put("expected", expected);
        result.put("actual", actual);
        result.put("lost", expected - actual);
        if (WATCH.equals(mode)) {
            result.put("retries", retries.get());
        }
        result.put("durationMs", durationMs);

        return result;
    }

    private void incrementOnce(final String mode, final AtomicLong retries) {
        switch (mode) {
            case GET_SET -> redis.opsForValue().set(KEY, Long.toString(currentValue() + 1));
            case INCR -> redis.opsForValue().increment(KEY);
            case WATCH -> incrementWithWatch(retries);
            case LUA -> redis.execute(INCREMENT_SCRIPT, List.of(KEY));
            default -> throw new IllegalStateException(mode);
        }
    }

    // EXEC, WATCH'tan sonra key değiştiyse boş döner (iptal); o zaman baştan.
    private void incrementWithWatch(final AtomicLong retries) {
        while (true) {
            final List<Object> result = redis.execute(new SessionCallback<List<Object>>() {

                @Override
                @SuppressWarnings("unchecked")
                public <K, V> List<Object> execute(final RedisOperations<K, V> operations) throws DataAccessException {
                    final RedisOperations<String, String> ops = (RedisOperations<String, String>) operations;
                    ops.watch(KEY);
                    final String current = ops.opsForValue().get(KEY);
                    final long next = current == null ? 1 : Long.parseLong(current) + 1;

                    ops.multi();
                    ops.opsForValue().set(KEY, Long.toString(next));
                    // GET'in cevabı başarılı EXEC'in sonucunu hiç boş bırakmaz; boş sonuç sadece iptal demek
                    ops.opsForValue().get(KEY);
                    return ops.exec();
                }
            }

            );

            if (result != null && !result.isEmpty()) {
                return;
            }
            retries.incrementAndGet();
        }
    }

    private long currentValue() {
        final String value = redis.opsForValue().get(KEY);
        if (value == null) {
            return 0;
        }
        return Long.parseLong(value);
    }
}
