package com.deveyk.orderflow.payment.application.payment.usecase;

import com.deveyk.orderflow.payment.domain.payment.exception.PaymentErrorCode;
import com.deveyk.orderflow.payment.domain.payment.model.OrderId;
import com.deveyk.orderflow.shared.application.UseCase;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;

// payment.void.requested (telafi C3).
public record VoidPaymentUseCase(OrderId orderId) implements UseCase {

    public VoidPaymentUseCase {

        if (orderId == null) {
            throw new DomainValidationException(PaymentErrorCode.PAYMENT_ID_REQUIRED);
        }

    }
}
