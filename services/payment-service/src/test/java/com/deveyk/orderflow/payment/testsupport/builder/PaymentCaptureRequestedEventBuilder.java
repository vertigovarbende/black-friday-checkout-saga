package com.deveyk.orderflow.payment.testsupport.builder;

import com.deveyk.orderflow.payment.testsupport.PaymentValidTestData;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.EventSourceNames;
import com.deveyk.orderflow.shared.messaging.contract.EventMetadata;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentCaptureRequestedPayload;
import com.deveyk.orderflow.shared.testsupport.TestDataBuilder;

import java.util.UUID;

public class PaymentCaptureRequestedEventBuilder implements TestDataBuilder<OrderflowEvent<PaymentCaptureRequestedPayload>> {

    private UUID eventId;
    private UUID orderId;

    public PaymentCaptureRequestedEventBuilder withValidValues() {
        this.eventId = UUID.randomUUID();
        this.orderId = UUID.randomUUID();
        return this;
    }

    public PaymentCaptureRequestedEventBuilder withOrderId(final UUID orderId) {
        this.orderId = orderId;
        return this;
    }

    @Override
    public OrderflowEvent<PaymentCaptureRequestedPayload> build() {
        final EventMetadata metadata = new EventMetadata(eventId, EventDefinitions.PAYMENT_CAPTURE_REQUESTED.eventType(),
                EventDefinitions.PAYMENT_CAPTURE_REQUESTED.aggregateType(), String.valueOf(orderId), EventSourceNames.ORCHESTRATOR_SERVICE, "1",
                PaymentValidTestData.LATER, null, null);

        return new OrderflowEvent<>(metadata, new PaymentCaptureRequestedPayload(orderId));
    }
}
