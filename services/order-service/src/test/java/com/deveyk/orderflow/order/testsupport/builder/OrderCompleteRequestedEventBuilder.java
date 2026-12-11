package com.deveyk.orderflow.order.testsupport.builder;

import com.deveyk.orderflow.order.testsupport.OrderValidTestData;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.EventSourceNames;
import com.deveyk.orderflow.shared.messaging.contract.EventMetadata;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCompleteRequestedPayload;
import com.deveyk.orderflow.shared.testsupport.TestDataBuilder;

import java.util.UUID;

// orchestrator'ın T5 komutu. eventId her builder'da yenidir: Kafka testler arasında temizlenmez.
public class OrderCompleteRequestedEventBuilder implements TestDataBuilder<OrderflowEvent<OrderCompleteRequestedPayload>> {

    private UUID eventId;
    private UUID orderId;
    private String correlationId;

    public OrderCompleteRequestedEventBuilder withValidValues() {
        this.eventId = UUID.randomUUID();
        this.orderId = UUID.randomUUID();
        return this;
    }

    public OrderCompleteRequestedEventBuilder withOrderId(final UUID orderId) {
        this.orderId = orderId;
        return this;
    }

    public OrderCompleteRequestedEventBuilder withCorrelationId(final String correlationId) {
        this.correlationId = correlationId;
        return this;
    }

    @Override
    public OrderflowEvent<OrderCompleteRequestedPayload> build() {
        final EventMetadata metadata = EventMetadata.builder()
                .eventId(eventId)
                .eventType(EventDefinitions.ORDER_COMPLETE_REQUESTED.eventType())
                .aggregateType(EventDefinitions.ORDER_COMPLETE_REQUESTED.aggregateType())
                .aggregateId(String.valueOf(orderId))
                .source(EventSourceNames.ORCHESTRATOR_SERVICE)
                .version("1")
                .occurredAt(OrderValidTestData.NOW)
                .correlationId(correlationId)
                .build();

        return new OrderflowEvent<>(metadata, new OrderCompleteRequestedPayload(orderId));
    }
}
