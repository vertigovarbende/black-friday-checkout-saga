package com.deveyk.orderflow.e2e;

import com.deveyk.orderflow.e2e.support.E2eContract;
import com.deveyk.orderflow.e2e.support.E2eTestData;
import com.deveyk.orderflow.e2e.support.KafkaConnectControl;
import com.deveyk.orderflow.e2e.support.OrderflowApi;
import com.deveyk.orderflow.e2e.support.response.CheckoutSagaResponse;
import com.deveyk.orderflow.e2e.support.response.NotificationResponse;
import com.deveyk.orderflow.e2e.support.response.OrderResponse;
import com.deveyk.orderflow.e2e.support.response.ProductResponse;
import com.deveyk.orderflow.e2e.support.response.WalletResponse;
import org.awaitility.Awaitility;
import org.awaitility.core.ConditionFactory;
import org.junit.jupiter.api.BeforeAll;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.UUID;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;

public abstract class OrderflowEndToEndTest {

    private static final Duration STARTUP_TIMEOUT = Duration.ofMinutes(2);
    private static final Duration POLL_INTERVAL = Duration.ofMillis(500);

    protected static final Duration TIMEOUT = Duration.ofSeconds(60);
    protected static final KafkaConnectControl CONNECT = new KafkaConnectControl(url("connect", 8083));

    protected static final OrderflowApi API = new OrderflowApi(
            url("order-service", 8081),
            url("product-service", 8082),
            url("payment-service", 8084),
            url("orchestrator-service", 8087),
            url("notification-service", 8085),
            url("feed-service", 8086)
    );

    @BeforeAll
    static void requireRunningSystem() {
        API.requireReady(STARTUP_TIMEOUT);
        CONNECT.requireRunning(E2eTestData.Connectors.ALL, STARTUP_TIMEOUT);
    }

    protected static ConditionFactory await(final String alias) {
        return await(alias, TIMEOUT);
    }

    protected static ConditionFactory await(final String alias, final Duration timeout) {
        return Awaitility.await(alias).atMost(timeout).pollInterval(POLL_INTERVAL);
    }

    // Loki'de testin satırları bu değerle bulunur.
    protected static String correlationId(final String scenario) {
        return "e2e-" + scenario + "-" + UUID.randomUUID();
    }

    // Compose'un verisi kalıcı: seed stoğu biterse sipariş stok reddine düşer, test başka bir şeyi dener.
    protected static ProductResponse getProductWithStock(final UUID productId) {
        final ProductResponse product = API.getProduct(productId);
        assertThat(product.available()).as("seed stock of product %s is used up; reset the volumes with down -v", productId).isPositive();
        return product;
    }

    // Saga bitene kadar sipariş PENDING kalır (semantic lock).
    protected static OrderResponse awaitFinalOrder(final UUID customerId, final UUID orderId) {
        return await("order %s final".formatted(orderId))
                .until(() -> API.getOrder(customerId, orderId), order -> !E2eContract.OrderStatus.PENDING.equals(order.status()));
    }

    // Bir siparişin birden çok bildirimi olabilir (ör. ORDER_COMPLETED ve CANCEL_REJECTED): tipiyle beklenir.
    protected static NotificationResponse awaitNotification(final UUID customerId, final UUID orderId, final String type) {
        return await("%s notification of order %s".formatted(type, orderId))
                .until(() -> API.findNotification(customerId, orderId, type), found -> found.isPresent())
                .orElseThrow();
    }

    // Saga order.created ile açılır; o zamana kadar okuma endpoint'i 404 döner.
    protected static CheckoutSagaResponse awaitSaga(final UUID orderId, final String expectation, final Predicate<CheckoutSagaResponse> condition) {
        return await("saga of order %s %s".formatted(orderId, expectation))
                .until(() -> API.findCheckoutSaga(orderId), saga -> saga.isPresent() && condition.test(saga.get()))
                .orElseThrow();
    }

    // Ödeme yetkilendirildi (T3): tutar cüzdanda tutuluyor.
    protected static void awaitPaymentHeld(final UUID orderId, final WalletResponse before, final BigDecimal amount) {
        await("payment of order %s held".formatted(orderId)).until(() -> API.getWallet(before.customerId()),
                wallet -> wallet.held().value().compareTo(before.held().value().add(amount)) == 0);
    }

    // Telafi stoğu geri aldı ya da stoğa hiç dokunulmadı.
    protected static void assertStockUnchanged(final ProductResponse before) {
        final ProductResponse after = API.getProduct(before.productId());
        assertThat(after.onHand()).as("onHand of product %s", before.productId()).isEqualTo(before.onHand());
        assertThat(after.reserved()).as("reserved of product %s", before.productId()).isEqualTo(before.reserved());
    }

    // Ödeme void edildi ya da hiç yapılmadı.
    protected static void assertWalletUnchanged(final WalletResponse before) {
        final WalletResponse after = API.getWallet(before.customerId());
        assertThat(after.balance().value()).as("balance of customer %s", before.customerId()).isEqualByComparingTo(before.balance().value());
        assertThat(after.held().value()).as("held of customer %s", before.customerId()).isEqualByComparingTo(before.held().value());
    }

    // Tahsilat yapıldı (T4): tutar bakiyeden düştü, tutulan tutar bırakıldı.
    protected static void assertWalletCharged(final WalletResponse before, final BigDecimal amount) {
        final WalletResponse after = API.getWallet(before.customerId());
        assertThat(after.balance().value()).as("balance of customer %s", before.customerId()).isEqualByComparingTo(before.balance().value().subtract(amount));
        assertThat(after.held().value()).as("held of customer %s", before.customerId()).isEqualByComparingTo(before.held().value());
    }

    private static String url(final String name, final int defaultPort) {
        return System.getProperty("orderflow.e2e." + name + "-url", "http://localhost:" + defaultPort);
    }
}
