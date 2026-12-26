package com.deveyk.orderflow.experiments.redis.atomic;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

// Deney 7.5–7.6: saniyelerce süren bir script. Redis o sürede başka komut işlemez.
@Component
public class BusyScriptExperiment {

    static final String KEY = "exp:atomic:busy";

    private static final Logger log = LoggerFactory.getLogger(BusyScriptExperiment.class);

    // ARGV[1]: saniye, ARGV[2]: '1' ise döngüden önce bir yazma (yazmış script SCRIPT KILL ile durdurulamaz)
    private static final RedisScript<Long> BUSY_SCRIPT = RedisScript.of("""
            if ARGV[2] == '1' then
                redis.call('SET', KEYS[1], 'written-by-busy-script')
            end
            local start = tonumber(redis.call('TIME')[1])
            while tonumber(redis.call('TIME')[1]) - start < tonumber(ARGV[1]) do
            end
            return 1
            """, Long.class);

    private final StringRedisTemplate redis;

    public BusyScriptExperiment(final StringRedisTemplate redis) {
        this.redis = redis;
    }

    public Map<String, Object> run(final int seconds, final boolean write) {
        final long startedAt = System.nanoTime();
        final Map<String, Object> result = new LinkedHashMap<>();
        result.put("seconds", seconds);
        result.put("write", write);

        try {
            redis.execute(BUSY_SCRIPT, List.of(KEY), Integer.toString(seconds), write ? "1" : "0");
            result.put("outcome", "finished");
        } catch (final RuntimeException e) {
            log.warn("Busy script failed", e);
            result.put("outcome", e.getClass().getSimpleName());
            result.put("message", rootMessage(e));
        }

        result.put("durationMs", TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt));
        return result;
    }

    private static String rootMessage(final Throwable throwable) {
        Throwable root = throwable;
        while (root.getCause() != null) {
            root = root.getCause();
        }
        return root.getMessage();
    }
}
