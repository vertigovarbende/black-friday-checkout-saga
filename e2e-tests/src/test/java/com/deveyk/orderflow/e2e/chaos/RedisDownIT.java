package com.deveyk.orderflow.e2e.chaos;

import com.deveyk.orderflow.e2e.OrderflowEndToEndTest;
import com.deveyk.orderflow.e2e.support.E2eContract.ErrorCode;
import com.deveyk.orderflow.e2e.support.E2eContract.FeedEventType;
import com.deveyk.orderflow.e2e.support.E2eContract.OrderStatus;
import com.deveyk.orderflow.e2e.support.E2eService;
import com.deveyk.orderflow.e2e.support.E2eTestData;
import com.deveyk.orderflow.e2e.support.FeedEventStream;
import com.deveyk.orderflow.e2e.support.PlaceOrderOutcome;
import com.deveyk.orderflow.e2e.support.response.WalletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

// Redis donar (docker pause): komutlar 200 ms'de timeout alır, devre açılır (09 §2); 09 §4'ün "Redis yoksa" sütunu.
// Her test Redis'i kendisi dondurur ve finally'de çözer.
class RedisDownIT extends OrderflowEndToEndTest {

    private static final Duration HEARTBEAT_WAIT = Duration.ofSeconds(30);

    @BeforeEach
    void requireRedisRunning() {
        DOCKER.awaitRedisReady();
    }

    @Test
    @DisplayName("Redis donukken kapısız sipariş: rate limit yerel kovaya düşer, saga Redis'e bağlı değil, sipariş COMPLETED")
    void givenRedisFrozen_whenOrderPlaced_thenCompleted() {
        // Given
        final UUID customerId = E2eTestData.Customer.ID;
        final UUID productId = E2eTestData.UsbCable.ID;
        getProductWithStock(productId);
        final WalletResponse walletBefore = API.getWallet(customerId);

        DOCKER.pauseRedis();
        try {
            // When
            final UUID orderId = API.placeOrder(customerId, correlationId("redis-down-checkout"), productId, 1);

            // Then
            assertThat(awaitFinalOrder(customerId, orderId).status()).isEqualTo(OrderStatus.COMPLETED);
            assertWalletCharged(walletBefore, E2eTestData.UsbCable.UNIT_PRICE);
        } finally {
            DOCKER.unpauseRedis();
        }
    }

    @Test
    @DisplayName("Redis donukken aynı müşteri art arda 11 sipariş verir: yerel kova sınırlar, 11.'si 429 GEN_012 alır")
    void givenRedisFrozen_whenBurstOfOrders_thenLocalBucketLimits() {
        // Given
        final UUID customerId = E2eTestData.NewCustomer.next();
        final String correlationId = correlationId("redis-down-rate-limit");

        DOCKER.pauseRedis();
        try {
            // When
            final List<PlaceOrderOutcome> passed = IntStream.range(0, E2eTestData.RateLimit.CAPACITY)
                    .mapToObj(ignored -> API.tryPlaceOrder(customerId, correlationId, E2eTestData.UnknownProduct.ID, 1))
                    .toList();

            final PlaceOrderOutcome limited = API.tryPlaceOrder(customerId, correlationId, E2eTestData.UnknownProduct.ID, 1);

            // Then
            assertThat(passed).allSatisfy(outcome -> assertThat(outcome.errorCode()).isEqualTo(ErrorCode.PRODUCT_NOT_AVAILABLE));
            assertThat(limited.errorCode()).isEqualTo(ErrorCode.TOO_MANY_REQUESTS);
        } finally {
            DOCKER.unpauseRedis();
        }
    }

    @Test
    @DisplayName("Redis donukken kapılı ürüne sipariş: 503 RDS_001 ve Retry-After, sipariş oluşmaz (fail-closed)")
    void givenFlashSaleRunning_whenRedisFrozen_thenGatedOrderUnavailable() {
        // Given
        final UUID productId = E2eTestData.SmartTv.ID;
        startSoldOutFlashSale(productId);

        DOCKER.pauseRedis();
        try {
            // When
            final PlaceOrderOutcome outcome = tryPlaceOrderAsNewCustomer(productId, "redis-down-flash-sale");

            // Then
            assertThat(outcome.status()).isEqualTo(503);
            assertThat(outcome.errorCode()).isEqualTo(ErrorCode.REDIS_UNAVAILABLE);
            assertThat(outcome.retryAfter()).isNotBlank();
        } finally {
            DOCKER.unpauseRedis();
        }
    }

    // Kesintide yayınlanan olaylar ya kaybolur (Kafka retry'ı biter, DLT) ya da geç gelir: devre açılmadan önce gönderilen
    // komut donmuş Redis'te bekler ve Redis dönünce çalışır (deney 8.2). İkisi de kabul, test onlara bakmaz.
    @Test
    @DisplayName("Redis donukken panel: SSE açık kalır (heartbeat), yeni bağlantı geri vermesiz açılır; Redis dönünce sonraki sipariş aynı bağlantıya gelir")
    void givenFeedConnected_whenRedisFrozenAndBack_thenFeedSurvivesAndResumes() {
        // Given
        try (FeedEventStream feed = API.openFeed()) {
            final long heartbeatsBefore = feed.heartbeats();

            // When
            DOCKER.pauseRedis();
            try {
                // Then
                await("heartbeat while Redis is frozen", HEARTBEAT_WAIT).until(() -> feed.heartbeats() > heartbeatsBefore);

                // Geri verme fail-open: bağlantı geri verilecek kayıt olmadan açılır (open ":connected"ı bekler).
                try (FeedEventStream openedWhileFrozen = API.openFeed()) {
                    assertThat(openedWhileFrozen.lastEventId()).isNull();
                }
            } finally {
                DOCKER.unpauseRedis();
            }

            awaitRedisCircuitClosed(E2eService.FEED);
            final UUID orderId = API.placeOrder(E2eTestData.NewCustomer.next(), correlationId("redis-down-feed"), E2eTestData.UsbCable.ID, 1);
            awaitFeedTypes(feed, orderId, FeedEventType.ORDER_CREATED, FeedEventType.ORDER_CANCELLED);
        }
    }
}
