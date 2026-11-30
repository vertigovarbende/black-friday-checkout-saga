package com.deveyk.orderflow.payment.adapter.in.messaging;

import com.deveyk.orderflow.payment.application.payment.usecase.CapturePaymentUseCase;
import com.deveyk.orderflow.payment.domain.payment.model.OrderId;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentCaptureRequestedPayload;
import com.deveyk.orderflow.shared.messaging.exception.InvalidEventException;
import com.deveyk.orderflow.shared.messaging.exception.MessagingErrorCode;

final class PaymentCaptureRequestedPayloadToUseCaseMapper {

    private PaymentCaptureRequestedPayloadToUseCaseMapper() {
    }

    static CapturePaymentUseCase toUseCase(final PaymentCaptureRequestedPayload payload) {

        if (payload.orderId() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.orderId");
        }

        return new CapturePaymentUseCase(new OrderId(payload.orderId()));
    }
}
