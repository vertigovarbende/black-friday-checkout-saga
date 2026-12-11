package com.deveyk.orderflow.payment.testsupport.builder;

import com.deveyk.orderflow.payment.testsupport.PaymentValidTestData;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.EventSourceNames;
import com.deveyk.orderflow.shared.messaging.contract.EventMetadata;
import com.deveyk.orderflow.shared.messaging.contract.MoneyAmount;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentAuthorizeRequestedPayload;
import com.deveyk.orderflow.shared.testsupport.TestDataBuilder;

import java.util.UUID;

// orchestrator'ın (adım 5) yayınlayacağı payment.authorize.requested zarfı. eventId ve orderId her builder'da yenidir:
// Kafka testler arasında temizlenmez (07, karar 13).
public class PaymentAuthorizeRequestedEventBuilder implements TestDataBuilder<OrderflowEvent<PaymentAuthorizeRequestedPayload>> {

    private UUID eventId;
    private UUID orderId;
    private UUID customerId;
    private MoneyAmount amount;

    // Müşterinin cüzdanından 514.80 TRY
    public PaymentAuthorizeRequestedEventBuilder withValidValues() {
        this.eventId = UUID.randomUUID();
        this.orderId = UUID.randomUUID();
        this.customerId = PaymentValidTestData.Customer.ID;
        this.amount = MoneyAmount.of(PaymentValidTestData.Order.AMOUNT, PaymentValidTestData.TRY);
        return this;
    }

    public PaymentAuthorizeRequestedEventBuilder withOrderId(final UUID orderId) {
        this.orderId = orderId;
        return this;
    }

    public PaymentAuthorizeRequestedEventBuilder withCustomerId(final UUID customerId) {
        this.customerId = customerId;
        return this;
    }

    public PaymentAuthorizeRequestedEventBuilder withAmount(final MoneyAmount amount) {
        this.amount = amount;
        return this;
    }

    @Override
    public OrderflowEvent<PaymentAuthorizeRequestedPayload> build() {
        final EventMetadata metadata = EventMetadata.builder()
                .eventId(eventId)
                .eventType(EventDefinitions.PAYMENT_AUTHORIZE_REQUESTED.eventType())
                .aggregateType(EventDefinitions.PAYMENT_AUTHORIZE_REQUESTED.aggregateType())
                .aggregateId(String.valueOf(orderId))
                .source(EventSourceNames.ORCHESTRATOR_SERVICE)
                .version("1")
                .occurredAt(PaymentValidTestData.NOW)
                .build();

        return new OrderflowEvent<>(metadata, PaymentAuthorizeRequestedPayload.builder()
                .orderId(orderId)
                .customerId(customerId)
                .amount(amount)
                .build());
    }
}
