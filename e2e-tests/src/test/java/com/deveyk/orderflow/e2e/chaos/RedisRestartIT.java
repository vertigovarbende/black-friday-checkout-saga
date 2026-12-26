package com.deveyk.orderflow.e2e.chaos;

import com.deveyk.orderflow.e2e.OrderflowEndToEndTest;
import com.deveyk.orderflow.e2e.support.E2eContract.ErrorCode;
import com.deveyk.orderflow.e2e.support.E2eContract.FeedChannel;
import com.deveyk.orderflow.e2e.support.E2eContract.FeedEventType;
import com.deveyk.orderflow.e2e.support.E2eService;
import com.deveyk.orderflow.e2e.support.E2eTestData;
import com.deveyk.orderflow.e2e.support.FeedEventStream;
import com.deveyk.orderflow.e2e.support.PlaceOrderOutcome;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;

// Redis yeniden başlar (docker restart): kalıcılık kapalı, boş açılır (09 §1); 09 §4'ün "Redis boş açılırsa" sütunu.
class RedisRestartIT extends OrderflowEndToEndTest {

    private static final int SALE_QUANTITY = 3;
    private static final int SOLD_BEFORE_RESTART = 2;
    private static final String SOLD_OUT = ErrorCode.FLASH_SALE_SOLD_OUT;

    // Redis dönerken order-service'in devresi açık olabilir: kapılı sipariş 503 alır, kaydedilmez, sayılmaz.
    private static final Predicate<PlaceOrderOutcome> ACCEPTED_SOLD_OUT_OR_UNAVAILABLE = ACCEPTED_OR_SOLD_OUT.or(outcome -> outcome.isRejectedWith(ErrorCode.REDIS_UNAVAILABLE));

    @BeforeEach
    void requireRedisRunning() {
        DOCKER.awaitRedisReady();
    }

    @Test
    @DisplayName("3'lük flash sale'de 2 sipariş, sonra Redis boş açılır: kapı siparişlerden yeniden kurulur, 1 sipariş daha kabul edilir, sonra ORD_024")
    void givenFlashSalePartlySold_whenRedisRestartsEmpty_thenGateRebuiltFromOrders() {
        // Given
        final UUID productId = E2eTestData.Keyboard.ID;
        awaitNoRunningFlashSale(productId);
        startSoldOutFlashSale(productId);

        startFlashSale(productId, SALE_QUANTITY);
        placeFlashSaleOrdersUntil(productId, "redis-restart-before", ACCEPTED_OR_SOLD_OUT,
                placed -> accepted(placed) == SOLD_BEFORE_RESTART);

        // When
        DOCKER.restartRedis();

        // Then
        // Kapı yok: ilk sipariş onu 3 - (satış başladığından beri verilen 2) ile kurar (09 §6).
        final List<PlaceOrderOutcome> outcomes = placeFlashSaleOrdersUntil(productId, "redis-restart-after", ACCEPTED_SOLD_OUT_OR_UNAVAILABLE,
                placed -> accepted(placed) > 0 && placed.getLast().isRejectedWith(SOLD_OUT));

        assertThat(accepted(outcomes)).isEqualTo(SALE_QUANTITY - SOLD_BEFORE_RESTART);
    }

    @Test
    @DisplayName("Panel bağlıyken Redis boş açılır: akış, consumer group ve abonelik yeniden kurulur, sonraki sipariş aynı bağlantıya gelir")
    void givenFeedConnected_whenRedisRestartsEmpty_thenFeedResumes() {
        // Given
        try (FeedEventStream feed = API.openFeed()) {

            // When
            DOCKER.restartRedis();

            // Then
            // XADD akışı yeniden açar, döngü NOGROUP alıp group'u 0'dan kurar, Lettuce kanala yeniden abone olur (09 §8).
            awaitRedisCircuitClosed(E2eService.FEED);
            await("feed-service resubscribed to %s".formatted(FeedChannel.LIVE))
                    .until(() -> DOCKER.redisChannelSubscribers(FeedChannel.LIVE) > 0);

            final UUID orderId = API.placeOrder(E2eTestData.NewCustomer.next(), correlationId("redis-restart-feed"), E2eTestData.UsbCable.ID, 1);
            awaitFeedTypes(feed, orderId, FeedEventType.ORDER_CREATED, FeedEventType.ORDER_CANCELLED);
        }
    }

    private static long accepted(final List<PlaceOrderOutcome> outcomes) {
        return outcomes.stream()
                .filter(PlaceOrderOutcome::isAccepted)
                .count();
    }
}
