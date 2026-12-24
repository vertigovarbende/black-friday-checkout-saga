package com.deveyk.orderflow.order.adapter.out.redis;

import com.deveyk.orderflow.order.application.ratelimit.port.RateLimitDecision;
import com.deveyk.orderflow.order.application.ratelimit.port.RateLimitPort;
import com.deveyk.orderflow.order.config.RateLimitProperties;
import com.deveyk.orderflow.order.domain.order.model.CustomerId;
import com.deveyk.orderflow.order.testsupport.contract.RateLimitPortContract;
import com.deveyk.orderflow.shared.testsupport.time.MutableClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class LocalRateLimitAdapterContractTest implements RateLimitPortContract {

    private final MutableClock clock = MutableClock.at(Instant.parse("2026-11-27T10:00:00Z"));
    private final LocalRateLimitAdapter adapter = new LocalRateLimitAdapter(new RateLimitProperties(true, CAPACITY, REFILL_PERIOD), clock);

    @Override
    public RateLimitPort rateLimitPort() {
        return adapter;
    }

    // Sözleşmenin dışında: sadece yerel kovada zaman ileri sarılabilir.
    @Test
    @DisplayName("Saat durunca bekleme süresi tam bir jetonun dolma süresidir; o kadar sonra bir istek daha geçer")
    void givenEmptiedBucket_whenOneTokenTimePasses_thenExactlyOneMoreAllowed() {
        // Given
        final CustomerId customerId = new CustomerId(UUID.randomUUID());
        IntStream.range(0, CAPACITY).forEach(i -> adapter.tryAcquire(customerId));
        final RateLimitDecision denied = adapter.tryAcquire(customerId);

        // When
        clock.advance(ONE_TOKEN);
        final RateLimitDecision afterWait = adapter.tryAcquire(customerId);
        final RateLimitDecision next = adapter.tryAcquire(customerId);

        // Then
        assertThat(denied.retryAfter()).isEqualTo(ONE_TOKEN);
        assertThat(afterWait.allowed()).isTrue();
        assertThat(next.allowed()).isFalse();
    }

    @Test
    @DisplayName("Uzun süre boşta kalan kova kapasitenin üstüne dolmaz")
    void givenIdleForLong_whenBurst_thenOnlyCapacityAllowed() {
        // Given
        final CustomerId customerId = new CustomerId(UUID.randomUUID());
        adapter.tryAcquire(customerId);
        clock.advance(Duration.ofHours(1));

        // When
        final long allowed = IntStream.range(0, CAPACITY * 2)
                .mapToObj(i -> adapter.tryAcquire(customerId))
                .filter(RateLimitDecision::allowed)
                .count();

        // Then
        assertThat(allowed).isEqualTo(CAPACITY);
    }
}
