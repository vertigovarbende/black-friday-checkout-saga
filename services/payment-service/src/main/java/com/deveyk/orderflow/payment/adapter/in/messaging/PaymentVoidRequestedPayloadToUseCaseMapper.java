package com.deveyk.orderflow.payment.adapter.in.messaging;

import com.deveyk.orderflow.payment.application.payment.usecase.VoidPaymentUseCase;
import com.deveyk.orderflow.payment.domain.payment.model.OrderId;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentVoidRequestedPayload;
import com.deveyk.orderflow.shared.messaging.exception.InvalidEventException;
import com.deveyk.orderflow.shared.messaging.exception.MessagingErrorCode;

final class PaymentVoidRequestedPayloadToUseCaseMapper {

    private PaymentVoidRequestedPayloadToUseCaseMapper() {
    }

    static VoidPaymentUseCase toUseCase(final PaymentVoidRequestedPayload payload) {

        if (payload.orderId() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.orderId");
        }

        return new VoidPaymentUseCase(new OrderId(payload.orderId()));
    }
}
