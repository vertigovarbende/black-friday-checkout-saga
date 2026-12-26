package com.deveyk.orderflow.shared.redis;

import com.deveyk.orderflow.shared.redis.RedisCircuitBreaker.State;
import com.deveyk.orderflow.shared.redis.exception.RedisErrorCode;
import com.deveyk.orderflow.shared.redis.exception.RedisUnavailableException;
import com.deveyk.orderflow.shared.redis.testsupport.MutableClock;
import io.lettuce.core.RedisBusyException;
import io.lettuce.core.RedisCommandExecutionException;
import io.lettuce.core.RedisCommandTimeoutException;
import io.lettuce.core.RedisConnectionException;
import io.lettuce.core.RedisException;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.RedisSystemException;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RedisGuardTest {

    private static final String USE = "rate-limit";
    private static final int FAILURE_THRESHOLD = 3;

    private final MutableClock clock = MutableClock.at(Instant.parse("2026-11-27T10:00:00Z"));
    private final RedisCircuitBreaker circuitBreaker = new RedisCircuitBreaker(FAILURE_THRESHOLD, Duration.ofSeconds(5), clock);
    private final SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
    private final RedisGuard redisGuard = new RedisGuard(circuitBreaker, meterRegistry);

    static Stream<Named<RuntimeException>> unavailableFailures() {
        return Stream.of(
                Named.of("komut timeout'u (deney 8.2)", new QueryTimeoutException("Redis command timed out")),
                Named.of("bağlantı kurulamadı", new RedisConnectionFailureException("Unable to connect to Redis")),
                Named.of("kopukken reddedildi (deney 8.5)", new RedisSystemException("Redis exception",
                        new RedisException("Currently not connected. Commands are rejected."))),
                Named.of("uzun script, BUSY (deney 7.5)", new RedisSystemException("Error in execution",
                        new RedisBusyException("BUSY Redis is busy running a script."))),
                Named.of("dolu bellek, OOM (09 §10)", new RedisSystemException("Error in execution",
                        new RedisCommandExecutionException("OOM command not allowed when used memory > 'maxmemory'."))),
                Named.of("Lettuce'un kendi API'si: komut timeout'u", new RedisCommandTimeoutException("Command timed out after 200 millisecond(s)")),
                Named.of("Lettuce'un kendi API'si: bağlantı kurulamadı", new RedisConnectionException("Unable to connect to localhost:6379")),
                Named.of("Lettuce'un kendi API'si: kopukken reddedildi", new RedisException("Currently not connected. Commands are rejected."))
        );
    }

    @Test
    @DisplayName("Redis cevap verirse sonucu döner, yedek çalışmaz")
    void givenRedisAnswers_whenCall_thenRedisResult() {
        // When
        final String result = redisGuard.call(USE, () -> "redis", () -> "fallback");

        // Then
        assertThat(result).isEqualTo("redis");
        assertThat(fallbackCount()).isZero();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("unavailableFailures")
    @DisplayName("Erişilebilirlik hatasında yedek çalışır; eşik kadar hata devreyi açar")
    void givenUnavailableFailure_whenCallThresholdTimes_thenFallbackAndCircuitOpen(final RuntimeException failure) {
        // When
        final List<String> results = IntStream.range(0, FAILURE_THRESHOLD)
                .mapToObj(i -> redisGuard.call(USE, failingWith(failure), () -> "fallback"))
                .toList();

        // Then
        assertThat(results).containsOnly("fallback");
        assertThat(fallbackCount()).isEqualTo(FAILURE_THRESHOLD);
        assertThat(circuitBreaker.state()).isEqualTo(State.OPEN);
    }

    @Test
    @DisplayName("Redis'in cevap verdiği hata (script'te ERR) yukarı fırlar, yedek çalışmaz, devreyi saymaz")
    void givenRedisAnswersWithError_whenCall_thenThrownAndNotCounted() {
        // Given
        final RedisSystemException scriptError = new RedisSystemException("Error in execution",
                new RedisCommandExecutionException("ERR user_script:1: Script attempted to access nonexistent global variable"));

        // When / Then
        for (int i = 0; i < FAILURE_THRESHOLD; i++) {
            assertThatThrownBy(() -> redisGuard.call(USE, failingWith(scriptError), () -> "fallback"))
                    .isSameAs(scriptError);
        }
        assertThat(circuitBreaker.state()).isEqualTo(State.CLOSED);
        assertThat(fallbackCount()).isZero();
    }

    @Test
    @DisplayName("Lettuce'un kendi API'sinde Redis'in cevap verdiği hata (NOGROUP) yukarı fırlar, devreyi saymaz")
    void givenLettuceCommandError_whenCall_thenThrownAndNotCounted() {
        // Given
        final RedisCommandExecutionException noGroup = new RedisCommandExecutionException("NOGROUP No such key 'orderflow:feed:events' or consumer group 'feed'");

        // When / Then
        for (int i = 0; i < FAILURE_THRESHOLD; i++) {
            assertThatThrownBy(() -> redisGuard.call(USE, failingWith(noGroup), () -> "fallback"))
                    .isSameAs(noGroup);
        }
        assertThat(circuitBreaker.state()).isEqualTo(State.CLOSED);
        assertThat(fallbackCount()).isZero();
    }

    @Test
    @DisplayName("Devre açıkken Redis çağrısı hiç yapılmaz, yedek hemen çalışır")
    void givenOpenCircuit_whenCall_thenRedisNotCalledAndFallback() {
        // Given
        failTimes(FAILURE_THRESHOLD, new QueryTimeoutException("Redis command timed out"));
        final AtomicInteger redisCalls = new AtomicInteger();

        // When
        final String result = redisGuard.call(USE, () -> {
            redisCalls.incrementAndGet();
            return "redis";
        }, () -> "fallback");

        // Then
        assertThat(result).isEqualTo("fallback");
        assertThat(redisCalls).hasValue(0);
    }

    @Test
    @DisplayName("callOrThrow: erişilebilirlik hatasında RedisUnavailableException (RDS_001), sebebiyle")
    void givenUnavailableFailure_whenCallOrThrow_thenRedisUnavailableWithCause() {
        // Given
        final QueryTimeoutException timeout = new QueryTimeoutException("Redis command timed out");

        // When / Then
        assertThatThrownBy(() -> redisGuard.callOrThrow("stock-gate", failingWith(timeout)))
                .isInstanceOfSatisfying(RedisUnavailableException.class, e -> {
                    assertThat(e.getErrorCode()).isEqualTo(RedisErrorCode.REDIS_UNAVAILABLE);
                    assertThat(e.getMessage()).isEqualTo("Redis is unavailable for stock-gate");
                    assertThat(e.getCause()).isSameAs(timeout);
                });
        assertThat(meterRegistry.counter(RedisGuard.FALLBACK_COUNTER, "use", "stock-gate").count()).isEqualTo(1);
    }

    @Test
    @DisplayName("callOrThrow: Lettuce'un kendi timeout'u da RedisUnavailableException olur (feed-service'in XADD IDMP'si)")
    void givenLettuceTimeout_whenCallOrThrow_thenRedisUnavailableWithCause() {
        // Given
        final RedisCommandTimeoutException timeout = new RedisCommandTimeoutException("Command timed out after 200 millisecond(s)");

        // When / Then
        assertThatThrownBy(() -> redisGuard.callOrThrow("feed-stream", failingWith(timeout)))
                .isInstanceOfSatisfying(RedisUnavailableException.class, e -> assertThat(e.getCause()).isSameAs(timeout));
        assertThat(meterRegistry.counter(RedisGuard.FALLBACK_COUNTER, "use", "feed-stream").count()).isEqualTo(1);
    }

    @Test
    @DisplayName("callOrThrow: devre açıkken Redis çağrısı yapılmadan RedisUnavailableException")
    void givenOpenCircuit_whenCallOrThrow_thenRedisUnavailableWithoutCall() {
        // Given
        failTimes(FAILURE_THRESHOLD, new QueryTimeoutException("Redis command timed out"));
        final AtomicInteger redisCalls = new AtomicInteger();

        // When / Then
        assertThatThrownBy(() -> redisGuard.callOrThrow("stock-gate", () -> redisCalls.incrementAndGet()))
                .isInstanceOfSatisfying(RedisUnavailableException.class, e -> assertThat(e.getCause()).isNull());
        assertThat(redisCalls).hasValue(0);
    }

    @Test
    @DisplayName("callOrThrow: Redis cevap verirse sonucu döner")
    void givenRedisAnswers_whenCallOrThrow_thenRedisResult() {
        // When
        final Long result = redisGuard.callOrThrow("stock-gate", () -> 9L);

        // Then
        assertThat(result).isEqualTo(9L);
    }

    private void failTimes(final int times, final RuntimeException failure) {
        for (int i = 0; i < times; i++) {
            redisGuard.call(USE, failingWith(failure), () -> "fallback");
        }
    }

    private static <T> Supplier<T> failingWith(final RuntimeException failure) {
        return () -> {
            throw failure;
        };
    }

    private double fallbackCount() {
        return meterRegistry.counter(RedisGuard.FALLBACK_COUNTER, "use", USE).count();
    }
}
