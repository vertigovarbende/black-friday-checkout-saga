package com.deveyk.orderflow.payment.adapter.out.persistence.payment;

import com.deveyk.orderflow.payment.domain.common.model.CustomerId;
import com.deveyk.orderflow.payment.domain.common.model.Money;
import com.deveyk.orderflow.payment.domain.payment.model.OrderId;
import com.deveyk.orderflow.payment.domain.payment.model.Payment;

import java.util.Currency;

final class PaymentEntityToDomainMapper {

    private PaymentEntityToDomainMapper() {
    }

    static Payment toDomain(final PaymentEntity entity) {
        return Payment.rehydrate()
                .id(new OrderId(entity.getId()))
                .customerId(entity.getCustomerId() == null ? null : new CustomerId(entity.getCustomerId()))
                .amount(entity.getAmount() == null ? null : new Money(entity.getAmount(), Currency.getInstance(entity.getCurrency())))
                .status(entity.getStatus())
                .declineReason(entity.getDeclineReason())
                .createdAt(entity.getRequestedAt())
                .lastModifiedAt(entity.getLastModifiedAt())
                .version(entity.getVersion())
                .build();
    }
}
