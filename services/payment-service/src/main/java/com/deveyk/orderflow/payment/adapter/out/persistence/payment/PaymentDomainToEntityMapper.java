package com.deveyk.orderflow.payment.adapter.out.persistence.payment;

import com.deveyk.orderflow.payment.domain.payment.model.Payment;

final class PaymentDomainToEntityMapper {

    private PaymentDomainToEntityMapper() {
    }

    static PaymentEntity toNewEntity(final Payment payment) {
        return PaymentEntity.builder()
                .id(payment.getId().value())
                .customerId(payment.getCustomerId() == null ? null : payment.getCustomerId().value())
                .amount(payment.getAmount() == null ? null : payment.getAmount().amount())
                .currency(payment.getAmount() == null ? null : payment.getAmount().currency().getCurrencyCode())
                .status(payment.getStatus())
                .declineReason(payment.getDeclineReason().orElse(null))
                .requestedAt(payment.getCreatedAt())
                .lastModifiedAt(payment.getLastModifiedAt())
                .build();
    }
}
