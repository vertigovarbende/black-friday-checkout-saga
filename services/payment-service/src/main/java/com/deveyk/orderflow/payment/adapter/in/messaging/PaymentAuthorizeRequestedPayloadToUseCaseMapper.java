package com.deveyk.orderflow.payment.adapter.in.messaging;

import com.deveyk.orderflow.payment.application.payment.usecase.AuthorizePaymentUseCase;
import com.deveyk.orderflow.payment.domain.common.model.CustomerId;
import com.deveyk.orderflow.payment.domain.common.model.Money;
import com.deveyk.orderflow.payment.domain.payment.model.OrderId;
import com.deveyk.orderflow.shared.messaging.contract.MoneyAmount;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentAuthorizeRequestedPayload;
import com.deveyk.orderflow.shared.messaging.exception.InvalidEventException;
import com.deveyk.orderflow.shared.messaging.exception.MessagingErrorCode;

import java.math.BigDecimal;
import java.util.Currency;

// Mesajın yapısı burada (MSG_00x); tutarın kuralları (pozitif, cüzdanın para birimi) domain'de (PAY_xxx).
final class PaymentAuthorizeRequestedPayloadToUseCaseMapper {

    private PaymentAuthorizeRequestedPayloadToUseCaseMapper() {
    }

    static AuthorizePaymentUseCase toUseCase(final PaymentAuthorizeRequestedPayload payload) {

        if (payload.orderId() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.orderId");
        }

        if (payload.customerId() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.customerId");
        }

        return new AuthorizePaymentUseCase(new OrderId(payload.orderId()), new CustomerId(payload.customerId()),
                toMoney(payload.amount()));
    }

    private static Money toMoney(final MoneyAmount amount) {

        if (amount == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.amount");
        }

        if (amount.amount() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.amount.amount");
        }

        if (amount.currency() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.amount.currency");
        }

        final BigDecimal value;
        final Currency currency;
        try {

            value = new BigDecimal(amount.amount());
            currency = Currency.getInstance(amount.currency());

        } catch (final IllegalArgumentException e) {   // NumberFormatException de bir IllegalArgumentException
            throw new InvalidEventException(MessagingErrorCode.INVALID_EVENT_FIELD, e, "payload.amount", amount);
        }

        return new Money(value, currency);
    }
}
