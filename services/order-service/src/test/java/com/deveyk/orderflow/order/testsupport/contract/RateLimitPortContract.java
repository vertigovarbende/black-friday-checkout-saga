package com.deveyk.orderflow.order.testsupport.contract;

import com.deveyk.orderflow.order.application.ratelimit.port.RateLimitDecision;
import com.deveyk.orderflow.order.application.ratelimit.port.RateLimitPort;
import com.deveyk.orderflow.order.domain.order.model.CustomerId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

// RateLimitPort sözleşmesi (07 §12.1). Aynı testler yerel kovaya (Surefire) ve Redis adapter'ına (Failsafe) karşı koşar.
// İkisi de varsayılan ayarla kurulur: 10 jeton, dakikada 10 (6 sn'de bir).
public interface RateLimitPortContract {

    int CAPACITY = 10;
    Duration REFILL_PERIOD = Duration.ofMinutes(1);
    Duration ONE_TOKEN = REFILL_PERIOD.dividedBy(CAPACITY);

    RateLimitPort rateLimitPort();

    @Test
    @DisplayName("Yeni müşteri kapasite kadar art arda istekte izin alır")
    default void givenNewCustomer_whenCapacityRequests_thenAllAllowed() {
        // Given
        final CustomerId customerId = newCustomer();

        // When
        final List<RateLimitDecision> decisions = acquire(customerId, CAPACITY);

        // Then
        assertThat(decisions).extracting(RateLimitDecision::allowed).containsOnly(true);
    }

    @Test
    @DisplayName("Kova boşalınca istek reddedilir; bekleme süresi bir jetonun dolma süresini geçmez")
    default void givenEmptiedBucket_whenRequest_thenDeniedWithRetryAfterUpToOneToken() {
        // Given
        final CustomerId customerId = newCustomer();
        acquire(customerId, CAPACITY);

        // When
        final RateLimitDecision decision = rateLimitPort().tryAcquire(customerId);

        // Then
        assertThat(decision.allowed()).isFalse();
        assertThat(decision.retryAfter()).isPositive().isLessThanOrEqualTo(ONE_TOKEN);
    }

    @Test
    @DisplayName("Kovası boşalan müşteri diğer müşteriyi etkilemez")
    default void givenOneCustomerEmptied_whenOtherCustomerRequests_thenAllowed() {
        // Given
        final CustomerId emptied = newCustomer();
        acquire(emptied, CAPACITY + 1);

        // When
        final RateLimitDecision decision = rateLimitPort().tryAcquire(newCustomer());

        // Then
        assertThat(decision.allowed()).isTrue();
    }

    private List<RateLimitDecision> acquire(final CustomerId customerId, final int times) {
        return IntStream.range(0, times)
                .mapToObj(i -> rateLimitPort().tryAcquire(customerId))
                .toList();
    }

    private static CustomerId newCustomer() {
        return new CustomerId(UUID.randomUUID());
    }
}
