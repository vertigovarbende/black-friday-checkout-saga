package com.deveyk.orderflow.orchestrator.testsupport;

import com.deveyk.orderflow.shared.messaging.EventDefinition;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.EventSourceNames;
import com.deveyk.orderflow.shared.messaging.contract.EventMetadata;
import com.deveyk.orderflow.shared.messaging.contract.MoneyAmount;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.checkout.CheckoutCancelRequestedPayload;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCancelledPayload;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCompletedPayload;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCreatedPayload;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentAuthorizeFailedPayload;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentAuthorizedPayload;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentCapturedPayload;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentVoidedPayload;
import com.deveyk.orderflow.shared.messaging.contract.stock.StockReleasedPayload;
import com.deveyk.orderflow.shared.messaging.contract.stock.StockReserveFailedPayload;
import com.deveyk.orderflow.shared.messaging.contract.stock.StockReservedPayload;

import java.util.List;
import java.util.UUID;

import static com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData.NOW;

// Saga'nın dinlediği mesajlar, gönderen servisin yazacağı gibi. Her çağrı yeni bir eventId alır; aynı mesajı iki kez
// göndermek için dönen nesne yeniden kullanılır. Sipariş OrchestratorValidTestData'dakidir: 2 × 257.40 = 514.80 TRY.
public final class SagaEvents {

    private static final MoneyAmount TOTAL_AMOUNT = MoneyAmount.of(OrchestratorValidTestData.Order.TOTAL_AMOUNT, OrchestratorValidTestData.TRY);
    private static final MoneyAmount UNIT_PRICE = MoneyAmount.of(OrchestratorValidTestData.Product.UNIT_PRICE, OrchestratorValidTestData.TRY);

    private SagaEvents() {
    }

    public static OrderflowEvent<OrderCreatedPayload> orderCreated(final UUID orderId) {
        return event(EventDefinitions.ORDER_CREATED, EventSourceNames.ORDER_SERVICE, orderId, new OrderCreatedPayload(orderId,
                OrchestratorValidTestData.Customer.ID, NOW, TOTAL_AMOUNT,
                List.of(new OrderCreatedPayload.Line(OrchestratorValidTestData.Product.ID, OrchestratorValidTestData.Order.QUANTITY, UNIT_PRICE))));
    }

    public static OrderflowEvent<StockReservedPayload> stockReserved(final UUID orderId) {
        return event(EventDefinitions.STOCK_RESERVED, EventSourceNames.PRODUCT_SERVICE, orderId, new StockReservedPayload(orderId, NOW));
    }

    public static OrderflowEvent<StockReserveFailedPayload> stockReserveFailed(final UUID orderId, final String reason) {
        return event(EventDefinitions.STOCK_RESERVE_FAILED, EventSourceNames.PRODUCT_SERVICE, orderId, new StockReserveFailedPayload(orderId, reason, OrchestratorValidTestData.Product.ID));
    }

    public static OrderflowEvent<PaymentAuthorizedPayload> paymentAuthorized(final UUID orderId) {
        return event(EventDefinitions.PAYMENT_AUTHORIZED, EventSourceNames.PAYMENT_SERVICE, orderId, new PaymentAuthorizedPayload(orderId, TOTAL_AMOUNT, NOW));
    }

    public static OrderflowEvent<PaymentAuthorizeFailedPayload> paymentAuthorizeFailed(final UUID orderId, final String reason) {
        return event(EventDefinitions.PAYMENT_AUTHORIZE_FAILED, EventSourceNames.PAYMENT_SERVICE, orderId, new PaymentAuthorizeFailedPayload(orderId, reason));
    }

    public static OrderflowEvent<PaymentCapturedPayload> paymentCaptured(final UUID orderId) {
        return event(EventDefinitions.PAYMENT_CAPTURED, EventSourceNames.PAYMENT_SERVICE, orderId, new PaymentCapturedPayload(orderId, TOTAL_AMOUNT, NOW));
    }

    public static OrderflowEvent<OrderCompletedPayload> orderCompleted(final UUID orderId) {
        return event(EventDefinitions.ORDER_COMPLETED, EventSourceNames.ORDER_SERVICE, orderId, new OrderCompletedPayload(orderId, OrchestratorValidTestData.Customer.ID, TOTAL_AMOUNT, NOW));
    }

    public static OrderflowEvent<PaymentVoidedPayload> paymentVoided(final UUID orderId) {
        return event(EventDefinitions.PAYMENT_VOIDED, EventSourceNames.PAYMENT_SERVICE, orderId, new PaymentVoidedPayload(orderId, NOW));
    }

    public static OrderflowEvent<StockReleasedPayload> stockReleased(final UUID orderId) {
        return event(EventDefinitions.STOCK_RELEASED, EventSourceNames.PRODUCT_SERVICE, orderId, new StockReleasedPayload(orderId, NOW));
    }

    // Müşterinin iptal isteği (order-service, adım 9a).
    public static OrderflowEvent<CheckoutCancelRequestedPayload> checkoutCancelRequested(final UUID orderId) {
        return event(EventDefinitions.CHECKOUT_CANCEL_REQUESTED, EventSourceNames.ORDER_SERVICE, orderId, new CheckoutCancelRequestedPayload(orderId, OrchestratorValidTestData.Customer.ID, NOW));
    }

    public static OrderflowEvent<OrderCancelledPayload> orderCancelled(final UUID orderId, final String reason) {
        return event(EventDefinitions.ORDER_CANCELLED, EventSourceNames.ORDER_SERVICE, orderId, new OrderCancelledPayload(orderId, OrchestratorValidTestData.Customer.ID, reason, NOW));
    }

    // Mapper testleri için: payload'ı eksik ya da bozuk bir mesaj. aggregateId zarfta boş olamaz, payload'dan bağımsızdır.
    public static <P> OrderflowEvent<P> withPayload(final EventDefinition definition, final P payload) {
        return event(definition, "test", UUID.randomUUID(), payload);
    }

    private static <P> OrderflowEvent<P> event(final EventDefinition definition, final String source, final UUID orderId, final P payload) {

        final EventMetadata metadata = EventMetadata.builder()
                .eventId(UUID.randomUUID())
                .eventType(definition.eventType())
                .aggregateType(definition.aggregateType())
                .aggregateId(orderId.toString())
                .source(source)
                .version("1")
                .occurredAt(NOW)
                .build();

        return new OrderflowEvent<>(metadata, payload);
    }
}
