package com.deveyk.orderflow.payment.application.payment.usecase;

import com.deveyk.orderflow.payment.domain.common.model.CustomerId;
import com.deveyk.orderflow.payment.domain.common.model.Money;
import com.deveyk.orderflow.payment.domain.payment.exception.PaymentErrorCode;
import com.deveyk.orderflow.payment.domain.payment.model.OrderId;
import com.deveyk.orderflow.shared.application.UseCase;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;

// payment.authorize.requested (saga T3). Müşteri ve tutarın kuralları domain'de (Payment.request).
public record AuthorizePaymentUseCase(OrderId orderId, CustomerId customerId, Money amount) implements UseCase {

    public AuthorizePaymentUseCase {

        if (orderId == null) {
            throw new DomainValidationException(PaymentErrorCode.PAYMENT_ID_REQUIRED);
        }

    }
}
