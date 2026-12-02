package com.deveyk.orderflow.orchestrator.adapter.in.messaging;

import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyPaymentCapturedUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentCapturedPayload;
import com.deveyk.orderflow.shared.messaging.exception.InvalidEventException;
import com.deveyk.orderflow.shared.messaging.exception.MessagingErrorCode;

// Saga sadece siparişi ve mesajın kimliğini (geçmişe yazılan messageId) kullanır; payload'ın diğer alanları okunmaz.
final class PaymentCapturedPayloadToUseCaseMapper {

    private PaymentCapturedPayloadToUseCaseMapper() {
    }

    static ApplyPaymentCapturedUseCase toUseCase(final OrderflowEvent<PaymentCapturedPayload> event) {

        if (event.payload().orderId() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.orderId");
        }

        return new ApplyPaymentCapturedUseCase(new OrderId(event.payload().orderId()), event.metadata().eventId());
    }
}
