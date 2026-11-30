package com.deveyk.orderflow.payment.domain.payment.exception;

import com.deveyk.orderflow.payment.domain.payment.model.OrderId;
import com.deveyk.orderflow.payment.domain.payment.model.PaymentStatus;
import com.deveyk.orderflow.shared.domain.exception.OrderflowInvalidStateException;

import java.io.Serial;

// Hedef duruma artık gidilemiyor (CAPTURED ödemeyi void etmek gibi): retry yok, DLT (checkout-saga.md §5).
public final class InvalidPaymentStateException extends OrderflowInvalidStateException {

    @Serial
    private static final long serialVersionUID = 1L;

    public InvalidPaymentStateException(final OrderId orderId, final PaymentStatus current, final PaymentStatus target) {
        super(PaymentErrorCode.INVALID_PAYMENT_STATE, orderId.value().toString(), current.name(), target.name());
    }
}
