package com.deveyk.orderflow.orchestrator.adapter.in.messaging;

import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyPaymentVoidedUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentVoidedPayload;
import com.deveyk.orderflow.shared.messaging.exception.InvalidEventException;
import com.deveyk.orderflow.shared.messaging.exception.MessagingErrorCode;

// Saga sadece siparişi ve mesajın kimliğini (geçmişe yazılan messageId) kullanır; payload'ın diğer alanları okunmaz.
final class PaymentVoidedPayloadToUseCaseMapper {

    private PaymentVoidedPayloadToUseCaseMapper() {
    }

    static ApplyPaymentVoidedUseCase toUseCase(final OrderflowEvent<PaymentVoidedPayload> event) {

        if (event.payload().orderId() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.orderId");
        }

        return new ApplyPaymentVoidedUseCase(new OrderId(event.payload().orderId()), event.metadata().eventId());
    }
}
