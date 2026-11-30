package com.deveyk.orderflow.payment.application.payment.usecase;

import com.deveyk.orderflow.payment.domain.payment.exception.PaymentErrorCode;
import com.deveyk.orderflow.payment.domain.payment.model.OrderId;
import com.deveyk.orderflow.shared.application.UseCase;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;

// payment.capture.requested (saga T4, dönüşü olmayan nokta).
public record CapturePaymentUseCase(OrderId orderId) implements UseCase {

    public CapturePaymentUseCase {

        if (orderId == null) {
            throw new DomainValidationException(PaymentErrorCode.PAYMENT_ID_REQUIRED);
        }

    }
}
