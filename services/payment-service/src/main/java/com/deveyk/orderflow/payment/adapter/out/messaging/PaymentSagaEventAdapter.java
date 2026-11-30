package com.deveyk.orderflow.payment.adapter.out.messaging;

import com.deveyk.orderflow.payment.application.payment.port.PaymentSagaEventPort;
import com.deveyk.orderflow.payment.domain.payment.model.DeclineReason;
import com.deveyk.orderflow.payment.domain.payment.model.OrderId;
import com.deveyk.orderflow.payment.domain.payment.model.Payment;
import com.deveyk.orderflow.shared.messaging.EventBuilder;
import com.deveyk.orderflow.shared.messaging.EventDefinition;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.EventSourceNames;
import com.deveyk.orderflow.shared.outbox.port.OutboxEventPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

// Saga'ya ödeme cevapları; key = aggregateId = orderId (event-catalog.md §1).
@Component
@RequiredArgsConstructor
class PaymentSagaEventAdapter implements PaymentSagaEventPort {

    private final EventBuilder eventBuilder;
    private final OutboxEventPort outboxEventPort;

    @Override
    public void publishPaymentAuthorized(final Payment payment) {
        append(EventDefinitions.PAYMENT_AUTHORIZED, payment.getId(), PaymentToPayloadMapper.toAuthorizedPayload(payment));
    }

    @Override
    public void publishPaymentAuthorizeFailed(final OrderId orderId, final DeclineReason reason) {
        append(EventDefinitions.PAYMENT_AUTHORIZE_FAILED, orderId, PaymentToPayloadMapper.toAuthorizeFailedPayload(orderId, reason));
    }

    @Override
    public void publishPaymentCaptured(final Payment payment) {
        append(EventDefinitions.PAYMENT_CAPTURED, payment.getId(), PaymentToPayloadMapper.toCapturedPayload(payment));
    }

    @Override
    public void publishPaymentVoided(final Payment payment) {
        append(EventDefinitions.PAYMENT_VOIDED, payment.getId(), PaymentToPayloadMapper.toVoidedPayload(payment));
    }

    private void append(final EventDefinition definition, final OrderId orderId, final Object payload) {
        outboxEventPort.append(definition.topic(), eventBuilder
                .newEvent(definition, orderId.value().toString(), payload)
                .withSource(EventSourceNames.PAYMENT_SERVICE)
                .build());
    }
}
