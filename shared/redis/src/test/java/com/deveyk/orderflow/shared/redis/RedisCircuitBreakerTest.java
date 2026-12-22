package com.deveyk.orderflow.shared.redis;

import com.deveyk.orderflow.shared.redis.RedisCircuitBreaker.State;
import com.deveyk.orderflow.shared.redis.testsupport.MutableClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class RedisCircuitBreakerTest {

    private static final int FAILURE_THRESHOLD = 3;
    private static final Duration OPEN_DURATION = Duration.ofSeconds(5);

    private final MutableClock clock = MutableClock.at(Instant.parse("2026-11-27T10:00:00Z"));
    private final RedisCircuitBreaker circuitBreaker = new RedisCircuitBreaker(FAILURE_THRESHOLD, OPEN_DURATION, clock);

    @Test
    @DisplayName("Eşiğin altındaki art arda hatalar devreyi açmaz")
    void givenFailuresBelowThreshold_whenTryAcquire_thenStaysClosed() {
        // Given
        circuitBreaker.onFailure();
        circuitBreaker.onFailure();

        // When
        final boolean acquired = circuitBreaker.tryAcquire();

        // Then
        assertThat(acquired).isTrue();
        assertThat(circuitBreaker.state()).isEqualTo(State.CLOSED);
    }

    @Test
    @DisplayName("Eşik kadar art arda hata devreyi açar; açık devre çağrıya izin vermez")
    void givenFailuresReachThreshold_whenTryAcquire_thenOpenAndRejected() {
        // Given
        failTimes(FAILURE_THRESHOLD);

        // When
        final boolean acquired = circuitBreaker.tryAcquire();

        // Then
        assertThat(acquired).isFalse();
        assertThat(circuitBreaker.state()).isEqualTo(State.OPEN);
    }

    @Test
    @DisplayName("Araya giren başarı sayacı sıfırlar: hatalar art arda değilse devre açılmaz")
    void givenSuccessBetweenFailures_whenThresholdReachedInTotal_thenStaysClosed() {
        // Given
        circuitBreaker.onFailure();
        circuitBreaker.onFailure();
        circuitBreaker.onSuccess();

        // When
        circuitBreaker.onFailure();
        circuitBreaker.onFailure();

        // Then
        assertThat(circuitBreaker.state()).isEqualTo(State.CLOSED);
    }

    @Test
    @DisplayName("Açık kalma süresi dolmadan devre açık kalır")
    void givenOpenCircuit_whenDurationNotElapsed_thenStillRejected() {
        // Given
        failTimes(FAILURE_THRESHOLD);
        clock.advance(OPEN_DURATION.minusMillis(1));

        // When
        final boolean acquired = circuitBreaker.tryAcquire();

        // Then
        assertThat(acquired).isFalse();
        assertThat(circuitBreaker.state()).isEqualTo(State.OPEN);
    }

    @Test
    @DisplayName("Süre dolunca tek bir deneme çağrısına izin verilir, ikincisine verilmez")
    void givenOpenDurationElapsed_whenTryAcquireTwice_thenOnlyOneTrial() {
        // Given
        failTimes(FAILURE_THRESHOLD);
        clock.advance(OPEN_DURATION);

        // When
        final boolean first = circuitBreaker.tryAcquire();
        final boolean second = circuitBreaker.tryAcquire();

        // Then
        assertThat(first).isTrue();
        assertThat(second).isFalse();
        assertThat(circuitBreaker.state()).isEqualTo(State.HALF_OPEN);
    }

    @Test
    @DisplayName("Deneme çağrısı başarırsa devre kapanır ve çağrılar yeniden Redis'e gider")
    void givenHalfOpen_whenTrialSucceeds_thenClosed() {
        // Given
        failTimes(FAILURE_THRESHOLD);
        clock.advance(OPEN_DURATION);
        circuitBreaker.tryAcquire();

        // When
        circuitBreaker.onSuccess();

        // Then
        assertThat(circuitBreaker.state()).isEqualTo(State.CLOSED);
        assertThat(circuitBreaker.tryAcquire()).isTrue();
        assertThat(circuitBreaker.tryAcquire()).isTrue();
    }

    @Test
    @DisplayName("Deneme çağrısı başaramazsa devre yeniden açılır ve süre baştan başlar")
    void givenHalfOpen_whenTrialFails_thenOpenAgainForFullDuration() {
        // Given
        failTimes(FAILURE_THRESHOLD);
        clock.advance(OPEN_DURATION);
        circuitBreaker.tryAcquire();

        // When
        circuitBreaker.onFailure();
        clock.advance(OPEN_DURATION.minusMillis(1));

        // Then
        assertThat(circuitBreaker.state()).isEqualTo(State.OPEN);
        assertThat(circuitBreaker.tryAcquire()).isFalse();
    }

    @Test
    @DisplayName("Devre açıkken gelen hatalar (yoldaki çağrılar) açık kalma süresini uzatmaz")
    void givenOpenCircuit_whenLateFailuresArrive_thenDurationUnchanged() {
        // Given
        failTimes(FAILURE_THRESHOLD);
        clock.advance(Duration.ofSeconds(3));

        // When
        circuitBreaker.onFailure();
        clock.advance(Duration.ofSeconds(2));

        // Then
        assertThat(circuitBreaker.tryAcquire()).isTrue();
        assertThat(circuitBreaker.state()).isEqualTo(State.HALF_OPEN);
    }

    private void failTimes(final int times) {
        for (int i = 0; i < times; i++) {
            circuitBreaker.onFailure();
        }
    }
}
