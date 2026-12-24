package com.deveyk.orderflow.orchestrator.adapter.out.redis;

import com.deveyk.orderflow.orchestrator.application.lock.model.JobLockResult;
import com.deveyk.orderflow.orchestrator.application.lock.port.JobLockPort;
import com.deveyk.orderflow.shared.redis.RedisGuard;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

// SET key token NX PX ttl; bırakma finally'de "token benimse sil" (deney 10.1, 10.2). Fail-open (RedisGuard.call):
// Redis yoksa iş kilitsiz çalışır (deney 10.3: kilit bir verimlilik kilidi). Watchdog yok.
@Slf4j
@Component
@RequiredArgsConstructor
class RedisJobLockAdapter implements JobLockPort {

    static final String USE = "job-lock";
    static final String KEY_PREFIX = "orderflow:orchestrator:lock:";

    static final String RELEASE_SCRIPT = "redis/job-lock-release.lua";
    private static final RedisScript<Long> RELEASE = RedisScript.of(new ClassPathResource(RELEASE_SCRIPT), Long.class);

    private final StringRedisTemplate redis;
    private final RedisGuard redisGuard;

    @Override
    public <T> JobLockResult<T> runExclusively(final String job, final Duration ttl, final Supplier<T> work) {

        final String key = key(job);
        final String token = UUID.randomUUID().toString();

        final Acquisition acquisition = redisGuard.call(USE, () -> acquire(key, token, ttl), () -> Acquisition.UNAVAILABLE);

        if (acquisition == Acquisition.HELD_ELSEWHERE) {
            return JobLockResult.skipped();
        }

        if (acquisition == Acquisition.UNAVAILABLE) {
            return JobLockResult.ranWithoutLock(work.get());
        }

        try {
            return JobLockResult.ran(work.get());
        } finally {
            release(job, key, token);
        }
    }

    static String key(final String job) {
        return KEY_PREFIX + job;
    }

    private Acquisition acquire(final String key, final String token, final Duration ttl) {
        if (Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(key, token, ttl))) {
            return Acquisition.ACQUIRED;
        }
        return Acquisition.HELD_ELSEWHERE;
    }

    private void release(final String job, final String key, final String token) {
        final Long released = redisGuard.call(USE, () -> redis.execute(RELEASE, List.of(key), token), () -> null);

        if (Long.valueOf(0).equals(released)) {
            log.warn("Job lock was no longer ours at release job={}: the run took longer than the lock ttl", job);
        }
    }

    private enum Acquisition {
        ACQUIRED,
        HELD_ELSEWHERE,
        UNAVAILABLE
    }
}
