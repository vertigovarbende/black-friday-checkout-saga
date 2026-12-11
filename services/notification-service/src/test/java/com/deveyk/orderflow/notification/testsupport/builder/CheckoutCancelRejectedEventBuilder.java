package com.deveyk.orderflow.notification.testsupport.builder;

import com.deveyk.orderflow.notification.domain.notification.model.CancelRejectionReason;
import com.deveyk.orderflow.notification.testsupport.NotificationValidTestData;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.EventSourceNames;
import com.deveyk.orderflow.shared.messaging.contract.EventMetadata;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.checkout.CheckoutCancelRejectedPayload;
import com.deveyk.orderflow.shared.testsupport.TestDataBuilder;

import java.util.UUID;

// orchestrator-service'in checkout.cancel.rejected zarfı. reason metin: bilinmeyen sebep testleri de bu builder'la kurulur.
public class CheckoutCancelRejectedEventBuilder implements TestDataBuilder<OrderflowEvent<CheckoutCancelRejectedPayload>> {

    private UUID orderId;
    private UUID customerId;
    private String reason;

    public CheckoutCancelRejectedEventBuilder withValidValues() {
        this.orderId = UUID.randomUUID();
        this.customerId = NotificationValidTestData.Customer.ID;
        this.reason = CancelRejectionReason.ALREADY_CAPTURED.name();
        return this;
    }

    public CheckoutCancelRejectedEventBuilder withReason(final String reason) {
        this.reason = reason;
        return this;
    }

    @Override
    public OrderflowEvent<CheckoutCancelRejectedPayload> build() {
        final EventMetadata metadata = EventMetadata.builder()
                .eventId(UUID.randomUUID())
                .eventType(EventDefinitions.CHECKOUT_CANCEL_REJECTED.eventType())
                .aggregateType(EventDefinitions.CHECKOUT_CANCEL_REJECTED.aggregateType())
                .aggregateId(String.valueOf(orderId))
                .source(EventSourceNames.ORCHESTRATOR_SERVICE)
                .version("1")
                .occurredAt(NotificationValidTestData.NOW)
                .build();

        return new OrderflowEvent<>(metadata, CheckoutCancelRejectedPayload.builder()
                .orderId(orderId)
                .customerId(customerId)
                .reason(reason)
                .build());
    }
}
