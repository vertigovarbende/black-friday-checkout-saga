package com.deveyk.orderflow.orchestrator.adapter.in.messaging;

import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyPaymentAuthorizedUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentAuthorizedPayload;
import com.deveyk.orderflow.shared.messaging.exception.InvalidEventException;
import com.deveyk.orderflow.shared.messaging.exception.MessagingErrorCode;

// Saga sadece siparişi ve mesajın kimliğini (geçmişe yazılan messageId) kullanır; payload'ın diğer alanları okunmaz.
final class PaymentAuthorizedPayloadToUseCaseMapper {

    private PaymentAuthorizedPayloadToUseCaseMapper() {
    }

    static ApplyPaymentAuthorizedUseCase toUseCase(final OrderflowEvent<PaymentAuthorizedPayload> event) {

        if (event.payload().orderId() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.orderId");
        }

        return new ApplyPaymentAuthorizedUseCase(new OrderId(event.payload().orderId()), event.metadata().eventId());
    }
}
