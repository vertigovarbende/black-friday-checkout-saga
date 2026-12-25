package com.deveyk.orderflow.feed.testsupport.builder;

import com.deveyk.orderflow.feed.testsupport.FeedValidTestData;
import com.deveyk.orderflow.shared.messaging.EventDefinition;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.EventSourceNames;
import com.deveyk.orderflow.shared.messaging.contract.EventMetadata;
import com.deveyk.orderflow.shared.messaging.contract.MoneyAmount;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCancelledPayload;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCompletedPayload;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCreatedPayload;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentCapturedPayload;

import java.util.List;
import java.util.UUID;

// feed-service'in dinlediği dört event'in zarfı (order-service ve payment-service üretir). Aynı eventId ile iki kez
// kurulan zarf, Kafka'nın aynı event'i yeniden teslim etmesinin karşılığı.
public final class FeedKafkaEvents {

    private static final MoneyAmount TOTAL = new MoneyAmount("514.80", "TRY");

    private FeedKafkaEvents() {
    }

    public static OrderflowEvent<OrderCreatedPayload> orderCreated(final UUID eventId, final UUID orderId) {
        return new OrderflowEvent<>(metadata(EventDefinitions.ORDER_CREATED, EventSourceNames.ORDER_SERVICE, eventId, orderId),
                OrderCreatedPayload.builder()
                        .orderId(orderId)
                        .customerId(UUID.randomUUID())
                        .placedAt(FeedValidTestData.NOW)
                        .totalAmount(TOTAL)
                        .lines(List.of(OrderCreatedPayload.Line.builder()
                                .productId(UUID.randomUUID())
                                .quantity(2)
                                .unitPrice(new MoneyAmount("257.40", "TRY"))
                                .build()))
                        .build());
    }

    public static OrderflowEvent<PaymentCapturedPayload> paymentCaptured(final UUID eventId, final UUID orderId) {
        return new OrderflowEvent<>(metadata(EventDefinitions.PAYMENT_CAPTURED, EventSourceNames.PAYMENT_SERVICE, eventId, orderId),
                PaymentCapturedPayload.builder()
                        .orderId(orderId)
                        .amount(TOTAL)
                        .capturedAt(FeedValidTestData.NOW)
                        .build());
    }

    public static OrderflowEvent<OrderCompletedPayload> orderCompleted(final UUID eventId, final UUID orderId) {
        return new OrderflowEvent<>(metadata(EventDefinitions.ORDER_COMPLETED, EventSourceNames.ORDER_SERVICE, eventId, orderId),
                OrderCompletedPayload.builder()
                        .orderId(orderId)
                        .customerId(UUID.randomUUID())
                        .totalAmount(TOTAL)
                        .completedAt(FeedValidTestData.NOW)
                        .build());
    }

    public static OrderflowEvent<OrderCancelledPayload> orderCancelled(final UUID eventId, final UUID orderId) {
        return new OrderflowEvent<>(metadata(EventDefinitions.ORDER_CANCELLED, EventSourceNames.ORDER_SERVICE, eventId, orderId),
                OrderCancelledPayload.builder()
                        .orderId(orderId)
                        .customerId(UUID.randomUUID())
                        .reason(FeedValidTestData.CANCELLATION_REASON)
                        .cancelledAt(FeedValidTestData.NOW)
                        .build());
    }

    private static EventMetadata metadata(final EventDefinition definition, final String source, final UUID eventId, final UUID orderId) {
        return EventMetadata.builder()
                .eventId(eventId)
                .eventType(definition.eventType())
                .aggregateType(definition.aggregateType())
                .aggregateId(String.valueOf(orderId))
                .source(source)
                .version("1")
                .occurredAt(FeedValidTestData.NOW)
                .build();
    }
}
