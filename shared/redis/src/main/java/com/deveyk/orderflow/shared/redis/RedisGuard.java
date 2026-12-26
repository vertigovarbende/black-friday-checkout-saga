package com.deveyk.orderflow.shared.redis;

import com.deveyk.orderflow.shared.redis.exception.RedisUnavailableException;
import io.lettuce.core.RedisException;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;

import java.util.function.Supplier;

@Slf4j
public class RedisGuard {

    static final String FALLBACK_COUNTER = "orderflow.redis.fallback";

    private final RedisCircuitBreaker circuitBreaker;
    private final MeterRegistry meterRegistry;

    public RedisGuard(final RedisCircuitBreaker circuitBreaker, final MeterRegistry meterRegistry) {
        this.circuitBreaker = circuitBreaker;
        this.meterRegistry = meterRegistry;
    }

    public <T> T call(final String use, final Supplier<T> redisCall, final Supplier<T> fallback) {
        if (!circuitBreaker.tryAcquire()) {
            return fallBack(use, fallback);
        }

        try {
            final T result = redisCall.get();
            circuitBreaker.onSuccess();
            return result;
        } catch (final DataAccessException | RedisException e) {
            if (!RedisFailures.isUnavailable(e)) {
                circuitBreaker.onSuccess();
                throw e;
            }
            circuitBreaker.onFailure();
            log.debug("Redis call failed use={}, falling back", use, e);
            return fallBack(use, fallback);
        }
    }

    public <T> T callOrThrow(final String use, final Supplier<T> redisCall) {
        if (!circuitBreaker.tryAcquire()) {
            countFallback(use);
            throw new RedisUnavailableException(use);
        }

        try {
            final T result = redisCall.get();
            circuitBreaker.onSuccess();
            return result;
        } catch (final DataAccessException | RedisException e) {
            if (!RedisFailures.isUnavailable(e)) {
                circuitBreaker.onSuccess();
                throw e;
            }
            circuitBreaker.onFailure();
            countFallback(use);
            throw new RedisUnavailableException(use, e);
        }
    }

    private <T> T fallBack(final String use, final Supplier<T> fallback) {
        countFallback(use);
        return fallback.get();
    }

    private void countFallback(final String use) {
        meterRegistry.counter(FALLBACK_COUNTER, "use", use).increment();
    }
}
