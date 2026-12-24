package com.deveyk.orderflow.experiments.redis.lock;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

// Kilit = bir key, değeri sahibin token'ı, ömrü TTL. Alma ve bırakmanın iki yolu yan yana (deney 10.1, 10.2).
@Component
class RedisLock {

    // "Token benimse sil": GET ile DEL arasına başka bir sahip giremez (deney 10.2).
    private static final RedisScript<Long> RELEASE_IF_OWNER = RedisScript.of("""
            if redis.call('GET', KEYS[1]) == ARGV[1] then
                return redis.call('DEL', KEYS[1])
            end
            return 0
            """, Long.class);

    // "Token benimse uzat": watchdog'un yaptığı (deney 10.3).
    private static final RedisScript<Long> EXTEND_IF_OWNER = RedisScript.of("""
            if redis.call('GET', KEYS[1]) == ARGV[1] then
                return redis.call('PEXPIRE', KEYS[1], ARGV[2])
            end
            return 0
            """, Long.class);

    private final StringRedisTemplate redis;

    RedisLock(final StringRedisTemplate redis) {
        this.redis = redis;
    }

    // Tek komut: SET key token NX PX ttl.
    boolean tryAcquireNx(final String key, final String token, final long ttlMs) {
        return Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(key, token, Duration.ofMillis(ttlMs)));
    }

    // İki komut: önce bak, boşsa yaz. Arada başka bir thread da "boş" görebilir (deney 7.1'deki get-set).
    boolean tryAcquireCheckThenSet(final String key, final String token, final long ttlMs) {
        if (Boolean.TRUE.equals(redis.hasKey(key))) {
            return false;
        }
        redis.opsForValue().set(key, token, Duration.ofMillis(ttlMs));
        return true;
    }

    // Kime ait olduğuna bakmadan siler.
    boolean releaseByDel(final String key) {
        return Boolean.TRUE.equals(redis.delete(key));
    }

    boolean releaseIfOwner(final String key, final String token) {
        return Long.valueOf(1).equals(redis.execute(RELEASE_IF_OWNER, List.of(key), token));
    }

    boolean extendIfOwner(final String key, final String token, final long ttlMs) {
        return Long.valueOf(1).equals(redis.execute(EXTEND_IF_OWNER, List.of(key), token, Long.toString(ttlMs)));
    }

    String owner(final String key) {
        return redis.opsForValue().get(key);
    }

    // Fencing token: her kilit alışında artan sayı (deney 10.3).
    long nextFencingToken(final String key) {
        return redis.opsForValue().increment(key);
    }
}
