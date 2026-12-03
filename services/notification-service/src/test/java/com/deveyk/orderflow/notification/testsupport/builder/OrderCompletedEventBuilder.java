package com.deveyk.orderflow.notification.testsupport.builder;

import com.deveyk.orderflow.notification.testsupport.NotificationValidTestData;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.EventSourceNames;
import com.deveyk.orderflow.shared.messaging.contract.EventMetadata;
import com.deveyk.orderflow.shared.messaging.contract.MoneyAmount;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCompletedPayload;
import com.deveyk.orderflow.shared.testsupport.TestDataBuilder;

import java.util.UUID;

// order-service'in order.completed zarfı. Her build yeni eventId alır: aynı siparişin yeniden yayınlanan cevabı da
// bu builder'la kurulur.
public class OrderCompletedEventBuilder implements TestDataBuilder<OrderflowEvent<OrderCompletedPayload>> {

    private UUID orderId;
    private UUID customerId;

    public OrderCompletedEventBuilder withValidValues() {
        this.orderId = UUID.randomUUID();
        this.customerId = NotificationValidTestData.Customer.ID;
        return this;
    }

    public OrderCompletedEventBuilder withOrderId(final UUID orderId) {
        this.orderId = orderId;
        return this;
    }

    @Override
    public OrderflowEvent<OrderCompletedPayload> build() {
        final EventMetadata metadata = new EventMetadata(UUID.randomUUID(), EventDefinitions.ORDER_COMPLETED.eventType(),
                EventDefinitions.ORDER_COMPLETED.aggregateType(), String.valueOf(orderId), EventSourceNames.ORDER_SERVICE, "1",
                NotificationValidTestData.NOW, null, null);

        return new OrderflowEvent<>(metadata, OrderCompletedPayload.builder()
                .orderId(orderId)
                .customerId(customerId)
                .totalAmount(new MoneyAmount("514.80", "TRY"))
                .completedAt(NotificationValidTestData.NOW)
                .build());
    }
}
