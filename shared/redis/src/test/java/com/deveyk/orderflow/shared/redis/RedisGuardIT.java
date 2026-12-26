package com.deveyk.orderflow.shared.redis;

import com.deveyk.orderflow.shared.redis.RedisCircuitBreaker.State;
import com.deveyk.orderflow.shared.redis.exception.RedisUnavailableException;
import com.deveyk.orderflow.shared.redis.testsupport.MutableClock;
import com.deveyk.orderflow.shared.redis.testsupport.SharedRedisTestContainerConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Deney 8'in otomatik hali: gerçek Redis dondurulur, ortak ayarlarla (200 ms timeout, devre kesici) ne olduğu ölçülür.
class RedisGuardIT extends SharedRedisTestContainerConfiguration {

    private static final String USE = "it";
    private static final String KEY = "orderflow:it:counter";
    private static final long FALLBACK = -1L;

    @Autowired
    private RedisGuard redisGuard;

    @Autowired
    private RedisCircuitBreaker circuitBreaker;

    @Autowired
    private StringRedisTemplate redis;

    @Autowired
    private MutableClock clock;

    @Test
    @DisplayName("Redis ayaktayken çağrı Redis'in cevabını döner")
    void givenRedisUp_whenCall_thenRedisAnswers() {
        // When
        final Long value = redisGuard.call(USE, this::increment, () -> FALLBACK);

        // Then
        assertThat(value).isPositive();
        assertThat(circuitBreaker.state()).isEqualTo(State.CLOSED);
    }

    @Test
    @DisplayName("Donmuş Redis'te ilk 3 çağrı ~200 ms'de yedeğe düşer, devre açılır, sonraki çağrı Redis'i beklemez")
    void givenRedisPaused_whenCalls_thenTimeoutsOpenCircuitAndFallbackBecomesImmediate() {
        // Given
        pauseRedis();

        // When
        final List<Long> timedOutMillis = IntStream.range(0, 3)
                .mapToObj(i -> millisOf(() -> redisGuard.call(USE, this::increment, () -> FALLBACK)))
                .toList();
        final long openCircuitMillis = millisOf(() -> redisGuard.call(USE, this::increment, () -> FALLBACK));

        // Then
        assertThat(timedOutMillis).allSatisfy(millis -> assertThat(millis).isBetween(150L, 1_000L));
        assertThat(circuitBreaker.state()).isEqualTo(State.OPEN);
        assertThat(openCircuitMillis).isLessThan(50L);
    }

    @Test
    @DisplayName("Redis dönünce, açık kalma süresi dolduktan sonraki deneme çağrısı devreyi kapatır")
    void givenOpenCircuitAndRedisBack_whenOpenDurationElapsed_thenTrialClosesCircuit() {
        // Given
        pauseRedis();
        IntStream.range(0, 3).forEach(i -> redisGuard.call(USE, this::increment, () -> FALLBACK));
        unpauseRedis();
        clock.advance(Duration.ofSeconds(5));

        // When
        final Long value = redisGuard.call(USE, this::increment, () -> FALLBACK);

        // Then
        assertThat(value).isPositive();
        assertThat(circuitBreaker.state()).isEqualTo(State.CLOSED);
    }

    @Test
    @DisplayName("Fail-closed kullanım donmuş Redis'te 1 sn içinde RedisUnavailableException alır")
    void givenRedisPaused_whenCallOrThrow_thenRedisUnavailableQuickly() {
        // Given
        pauseRedis();

        // When / Then
        final long millis = millisOf(() -> {
            assertThatThrownBy(() -> redisGuard.callOrThrow(USE, this::increment))
                    .isInstanceOf(RedisUnavailableException.class);
            return null;
        });
        assertThat(millis).isLessThan(1_000L);
    }

    private Long increment() {
        return redis.opsForValue().increment(KEY);
    }

    private static long millisOf(final Supplier<?> call) {
        final long startedAt = System.nanoTime();
        call.get();
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt);
    }
}
