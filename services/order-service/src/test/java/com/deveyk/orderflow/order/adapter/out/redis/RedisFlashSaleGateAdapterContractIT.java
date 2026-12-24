package com.deveyk.orderflow.order.adapter.out.redis;

import com.deveyk.orderflow.order.application.order.model.FlashSaleGateLine;
import com.deveyk.orderflow.order.application.order.model.FlashSaleGateResult;
import com.deveyk.orderflow.order.application.order.port.FlashSaleGatePort;
import com.deveyk.orderflow.order.domain.common.model.ProductId;
import com.deveyk.orderflow.order.domain.common.model.Quantity;
import com.deveyk.orderflow.order.domain.product.model.FlashSale;
import com.deveyk.orderflow.order.testsupport.OrderTestContainerConfiguration;
import com.deveyk.orderflow.order.testsupport.contract.FlashSaleGatePortContract;
import com.deveyk.orderflow.shared.redis.exception.RedisUnavailableException;
import com.deveyk.orderflow.shared.testsupport.container.OrderflowContainers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.annotation.DirtiesContext;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RedisFlashSaleGateAdapterContractIT extends OrderTestContainerConfiguration implements FlashSaleGatePortContract {

    private static final int THREADS = 32;

    @Autowired
    private RedisFlashSaleGateAdapter adapter;

    @Autowired
    private StringRedisTemplate redis;

    @Override
    public FlashSaleGatePort gatePort() {
        return adapter;
    }

    // Sözleşmenin dışında, sadece Redis adapter'ına özgü.
    @Test
    @DisplayName("32 thread 10'luk kapıya yarışır: tam 10'u geçer, kapı 0'da kalır, eksiye inmez (deney 7.3)")
    void givenConcurrentBuyers_whenTake_thenExactlyGateSizeTakenAndGateZero() throws Exception {
        // Given
        final ProductId productId = new ProductId(UUID.randomUUID());
        final FlashSale sale = sale(10);
        adapter.seed(productId, sale, new Quantity(10));
        final List<FlashSaleGateLine> oneItem = List.of(new FlashSaleGateLine(productId, sale, new Quantity(1)));

        // When
        final List<FlashSaleGateResult> results;
        try (ExecutorService executor = Executors.newFixedThreadPool(THREADS)) {
            final List<CompletableFuture<FlashSaleGateResult>> futures = IntStream.range(0, THREADS * 2)
                    .mapToObj(i -> CompletableFuture.supplyAsync(() -> adapter.take(oneItem), executor))
                    .toList();
            results = futures.stream()
                    .map(future -> future.orTimeout(10, TimeUnit.SECONDS).join())
                    .toList();
        }

        // Then
        assertThat(results).filteredOn(result -> result.equals(FlashSaleGateResult.taken())).hasSize(10);
        assertThat(results).filteredOn(result -> result.equals(FlashSaleGateResult.soldOut(productId))).hasSize(THREADS * 2 - 10);
        assertThat(redis.opsForValue().get(RedisFlashSaleGateAdapter.key(productId, sale))).isEqualTo("0");
    }

    @Test
    @DisplayName("Kapının key'i satışın sonunda ölür (PXAT)")
    void givenSeededGate_whenReadTtl_thenExpiresAtSaleEnd() {
        // Given
        final ProductId productId = new ProductId(UUID.randomUUID());
        final FlashSale sale = sale(5);

        // When
        adapter.seed(productId, sale, new Quantity(5));

        // Then
        final Long ttlMs = redis.getExpire(RedisFlashSaleGateAdapter.key(productId, sale), TimeUnit.MILLISECONDS);
        assertThat(ttlMs).isPositive().isLessThanOrEqualTo(Duration.ofHours(1).toMillis());
    }

    // Devre kesicinin açık durumu context'te kalır: sonraki testler açık devreyle başlamasın diye context yeniden kurulur.
    @Test
    @DirtiesContext
    @DisplayName("Redis donunca kapı fail-closed: RedisUnavailableException (503 RDS_001)")
    void givenRedisPaused_whenTake_thenRedisUnavailable() {
        // Given
        final ProductId productId = new ProductId(UUID.randomUUID());
        final FlashSale sale = sale(5);
        adapter.seed(productId, sale, new Quantity(5));
        OrderflowContainers.pause(REDIS);

        try {
            // When / Then
            assertThatThrownBy(() -> adapter.take(List.of(new FlashSaleGateLine(productId, sale, new Quantity(1)))))
                    .isInstanceOf(RedisUnavailableException.class);
        } finally {
            OrderflowContainers.unpause(REDIS);
        }
    }

    private static FlashSale sale(final int quantity) {
        final Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        return new FlashSale(new Quantity(quantity), now, now.plus(Duration.ofHours(1)));
    }
}
