package com.deveyk.orderflow.payment.domain.payment.exception;

import com.deveyk.orderflow.payment.domain.payment.model.OrderId;
import com.deveyk.orderflow.shared.domain.exception.OrderflowResourceNotFoundException;

import java.io.Serial;

public final class PaymentNotFoundException extends OrderflowResourceNotFoundException {

    @Serial
    private static final long serialVersionUID = 1L;

    public PaymentNotFoundException(final OrderId orderId) {
        super(PaymentErrorCode.PAYMENT_NOT_FOUND, orderId.value().toString());
    }
}
