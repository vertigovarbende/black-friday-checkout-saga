package com.deveyk.orderflow.notification.testsupport.builder;

import com.deveyk.orderflow.notification.domain.notification.model.CancellationReason;
import com.deveyk.orderflow.notification.testsupport.NotificationValidTestData;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.EventSourceNames;
import com.deveyk.orderflow.shared.messaging.contract.EventMetadata;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCancelledPayload;
import com.deveyk.orderflow.shared.testsupport.TestDataBuilder;

import java.util.UUID;

// order-service'in order.cancelled zarfı. reason metin: bilinmeyen sebep testleri de bu builder'la kurulur.
public class OrderCancelledEventBuilder implements TestDataBuilder<OrderflowEvent<OrderCancelledPayload>> {

    private UUID orderId;
    private UUID customerId;
    private String reason;

    public OrderCancelledEventBuilder withValidValues() {
        this.orderId = UUID.randomUUID();
        this.customerId = NotificationValidTestData.Customer.ID;
        this.reason = CancellationReason.PAYMENT_DECLINED.name();
        return this;
    }

    public OrderCancelledEventBuilder withReason(final String reason) {
        this.reason = reason;
        return this;
    }

    @Override
    public OrderflowEvent<OrderCancelledPayload> build() {
        final EventMetadata metadata = new EventMetadata(UUID.randomUUID(), EventDefinitions.ORDER_CANCELLED.eventType(),
                EventDefinitions.ORDER_CANCELLED.aggregateType(), String.valueOf(orderId), EventSourceNames.ORDER_SERVICE, "1",
                NotificationValidTestData.NOW, null, null);

        return new OrderflowEvent<>(metadata, OrderCancelledPayload.builder()
                .orderId(orderId)
                .customerId(customerId)
                .reason(reason)
                .cancelledAt(NotificationValidTestData.NOW)
                .build());
    }
}
