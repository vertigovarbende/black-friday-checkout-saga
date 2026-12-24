package com.deveyk.orderflow.order.adapter.out.redis;

import com.deveyk.orderflow.order.application.ratelimit.port.RateLimitDecision;
import com.deveyk.orderflow.order.application.ratelimit.port.RateLimitPort;
import com.deveyk.orderflow.order.domain.order.model.CustomerId;
import com.deveyk.orderflow.order.testsupport.OrderTestContainerConfiguration;
import com.deveyk.orderflow.order.testsupport.contract.RateLimitPortContract;
import com.deveyk.orderflow.shared.testsupport.container.OrderflowContainers;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.annotation.DirtiesContext;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class RedisRateLimitAdapterContractIT extends OrderTestContainerConfiguration implements RateLimitPortContract {

    private static final String FALLBACK_COUNTER = "orderflow.redis.fallback";

    @Autowired
    private RedisRateLimitAdapter adapter;

    @Autowired
    private StringRedisTemplate redis;

    @Autowired
    private MeterRegistry meterRegistry;

    @Override
    public RateLimitPort rateLimitPort() {
        return adapter;
    }

    // Sözleşmenin dışında, sadece Redis adapter'ına özgü.
    @Test
    @DisplayName("Kova key'i Redis'te TTL'li durur; ömrü en fazla kovanın dolma süresidir (deney 9.5)")
    void givenRequest_whenAcquire_thenBucketKeyExpiresWithinRefillTime() {
        // Given
        final CustomerId customerId = new CustomerId(UUID.randomUUID());

        // When
        adapter.tryAcquire(customerId);

        // Then
        final Long ttlMs = redis.getExpire(RedisRateLimitAdapter.key(customerId), TimeUnit.MILLISECONDS);
        assertThat(ttlMs).isPositive().isLessThanOrEqualTo(REFILL_PERIOD.toMillis());
    }

    // Devre kesicinin durumu context'te kalır: sonraki testler açık devreyle başlamasın diye context yeniden kurulur.
    @Test
    @DirtiesContext
    @DisplayName("Redis donunca yerel kova karar verir: kapasite kadar izin, sonra ret; her karar yedek sayacında")
    void givenRedisPaused_whenBurst_thenLocalBucketDecides() {
        // Given
        final CustomerId customerId = new CustomerId(UUID.randomUUID());
        final double fallbacksBefore = fallbackCount();
        OrderflowContainers.pause(REDIS);

        try {
            // When
            final List<RateLimitDecision> decisions = IntStream.range(0, CAPACITY + 1)
                    .mapToObj(i -> adapter.tryAcquire(customerId))
                    .toList();

            // Then
            assertThat(decisions.subList(0, CAPACITY)).extracting(RateLimitDecision::allowed).containsOnly(true);
            assertThat(decisions.get(CAPACITY).allowed()).isFalse();
            assertThat(fallbackCount() - fallbacksBefore).isEqualTo(CAPACITY + 1);
        } finally {
            OrderflowContainers.unpause(REDIS);
        }
    }

    private double fallbackCount() {
        return meterRegistry.counter(FALLBACK_COUNTER, "use", RedisRateLimitAdapter.USE).count();
    }
}
