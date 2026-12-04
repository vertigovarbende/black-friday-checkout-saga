package com.deveyk.orderflow.payment.testsupport.builder;

import com.deveyk.orderflow.payment.testsupport.PaymentValidTestData;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.EventSourceNames;
import com.deveyk.orderflow.shared.messaging.contract.EventMetadata;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentVoidRequestedPayload;
import com.deveyk.orderflow.shared.testsupport.TestDataBuilder;

import java.util.UUID;

public class PaymentVoidRequestedEventBuilder implements TestDataBuilder<OrderflowEvent<PaymentVoidRequestedPayload>> {

    private UUID eventId;
    private UUID orderId;

    public PaymentVoidRequestedEventBuilder withValidValues() {
        this.eventId = UUID.randomUUID();
        this.orderId = UUID.randomUUID();
        return this;
    }

    public PaymentVoidRequestedEventBuilder withOrderId(final UUID orderId) {
        this.orderId = orderId;
        return this;
    }

    @Override
    public OrderflowEvent<PaymentVoidRequestedPayload> build() {
        final EventMetadata metadata = EventMetadata.builder()
                .eventId(eventId)
                .eventType(EventDefinitions.PAYMENT_VOID_REQUESTED.eventType())
                .aggregateType(EventDefinitions.PAYMENT_VOID_REQUESTED.aggregateType())
                .aggregateId(String.valueOf(orderId))
                .source(EventSourceNames.ORCHESTRATOR_SERVICE)
                .version("1")
                .occurredAt(PaymentValidTestData.LATER)
                .build();

        return new OrderflowEvent<>(metadata, new PaymentVoidRequestedPayload(orderId));
    }
}
