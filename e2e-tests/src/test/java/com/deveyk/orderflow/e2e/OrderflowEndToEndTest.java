package com.deveyk.orderflow.e2e;

import com.deveyk.orderflow.e2e.support.E2eTestData;
import com.deveyk.orderflow.e2e.support.KafkaConnectControl;
import com.deveyk.orderflow.e2e.support.OrderflowApi;
import com.deveyk.orderflow.e2e.support.response.CheckoutSagaResponse;
import com.deveyk.orderflow.e2e.support.response.NotificationResponse;
import com.deveyk.orderflow.e2e.support.response.OrderResponse;
import org.awaitility.Awaitility;
import org.awaitility.core.ConditionFactory;
import org.junit.jupiter.api.BeforeAll;

import java.time.Duration;
import java.util.UUID;
import java.util.function.Predicate;

// Spring context açmaz: compose'da ayakta olan sisteme (core + apps, dört connector kayıtlı) HTTP ile istek atar.
// Adresler -Dorderflow.e2e.<ad>-url ile ezilir; varsayılanlar compose'un host portları.
public abstract class OrderflowEndToEndTest {

    protected static final Duration TIMEOUT = Duration.ofSeconds(60);
    private static final Duration STARTUP_TIMEOUT = Duration.ofMinutes(2);
    private static final Duration POLL_INTERVAL = Duration.ofMillis(500);

    protected static final OrderflowApi API = new OrderflowApi(
            url("order-service", 8081),
            url("product-service", 8082),
            url("payment-service", 8084),
            url("orchestrator-service", 8087),
            url("notification-service", 8085)
    );

    protected static final KafkaConnectControl CONNECT = new KafkaConnectControl(url("connect", 8083));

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

    // Saga bitene kadar sipariş PENDING kalır (semantic lock).
    protected static OrderResponse awaitFinalOrder(final UUID customerId, final UUID orderId) {
        return await("order %s final".formatted(orderId))
                .until(() -> API.getOrder(customerId, orderId), order -> !"PENDING".equals(order.status()));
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

    private static String url(final String name, final int defaultPort) {
        return System.getProperty("orderflow.e2e." + name + "-url", "http://localhost:" + defaultPort);
    }
}
