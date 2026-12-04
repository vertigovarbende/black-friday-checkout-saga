package com.deveyk.orderflow.order.testsupport.builder;

import com.deveyk.orderflow.order.domain.order.model.CancellationReason;
import com.deveyk.orderflow.order.testsupport.OrderValidTestData;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.EventSourceNames;
import com.deveyk.orderflow.shared.messaging.contract.EventMetadata;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCancelRequestedPayload;
import com.deveyk.orderflow.shared.testsupport.TestDataBuilder;

import java.util.UUID;

// orchestrator'ın C1 komutu. reason metin: bilinmeyen sebep testleri de bu builder'la kurulur.
public class OrderCancelRequestedEventBuilder implements TestDataBuilder<OrderflowEvent<OrderCancelRequestedPayload>> {

    private UUID eventId;
    private UUID orderId;
    private String reason;

    public OrderCancelRequestedEventBuilder withValidValues() {
        this.eventId = UUID.randomUUID();
        this.orderId = UUID.randomUUID();
        this.reason = CancellationReason.PAYMENT_DECLINED.name();
        return this;
    }

    public OrderCancelRequestedEventBuilder withOrderId(final UUID orderId) {
        this.orderId = orderId;
        return this;
    }

    public OrderCancelRequestedEventBuilder withReason(final String reason) {
        this.reason = reason;
        return this;
    }

    @Override
    public OrderflowEvent<OrderCancelRequestedPayload> build() {
        final EventMetadata metadata = EventMetadata.builder()
                .eventId(eventId)
                .eventType(EventDefinitions.ORDER_CANCEL_REQUESTED.eventType())
                .aggregateType(EventDefinitions.ORDER_CANCEL_REQUESTED.aggregateType())
                .aggregateId(String.valueOf(orderId))
                .source(EventSourceNames.ORCHESTRATOR_SERVICE)
                .version("1")
                .occurredAt(OrderValidTestData.NOW)
                .build();

        return new OrderflowEvent<>(metadata, new OrderCancelRequestedPayload(orderId, reason));
    }
}
