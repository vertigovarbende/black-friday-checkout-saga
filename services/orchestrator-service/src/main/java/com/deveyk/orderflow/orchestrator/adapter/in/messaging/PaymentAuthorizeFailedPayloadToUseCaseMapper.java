package com.deveyk.orderflow.orchestrator.adapter.in.messaging;

import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyPaymentAuthorizeFailedUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.PaymentDeclineReason;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentAuthorizeFailedPayload;
import com.deveyk.orderflow.shared.messaging.exception.InvalidEventException;
import com.deveyk.orderflow.shared.messaging.exception.MessagingErrorCode;

// Sebep metin olarak gelir, burada PaymentDeclineReason'a çevrilir; bilinmeyen sebep bozuk mesajdır (MSG_003 → retry yok, DLT).
// Sebebin saga'daki anlamı (iptal sebebi, *_CLOSED) domain'de.
final class PaymentAuthorizeFailedPayloadToUseCaseMapper {

    private PaymentAuthorizeFailedPayloadToUseCaseMapper() {
    }

    static ApplyPaymentAuthorizeFailedUseCase toUseCase(final OrderflowEvent<PaymentAuthorizeFailedPayload> event) {

        final PaymentAuthorizeFailedPayload payload = event.payload();

        if (payload.orderId() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.orderId");
        }

        if (payload.reason() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.reason");
        }

        return new ApplyPaymentAuthorizeFailedUseCase(new OrderId(payload.orderId()), event.metadata().eventId(), toReason(payload.reason()));
    }

    private static PaymentDeclineReason toReason(final String reason) {
        try {
            return PaymentDeclineReason.valueOf(reason);
        } catch (final IllegalArgumentException e) {
            throw new InvalidEventException(MessagingErrorCode.INVALID_EVENT_FIELD, e, "payload.reason", reason);
        }
    }
}
