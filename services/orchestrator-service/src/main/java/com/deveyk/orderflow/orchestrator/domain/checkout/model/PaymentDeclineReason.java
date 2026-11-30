package com.deveyk.orderflow.orchestrator.domain.checkout.model;

import java.util.Optional;

// payment.authorize.failed'in sebepleri (event-catalog.md §3). İkisi de PAYMENT_DECLINED olur; PAYMENT_CLOSED sadece
// telafide gelebilir ve iptal sebebi olmaz (checkout-saga.md §6).
public enum PaymentDeclineReason {

    INSUFFICIENT_FUNDS(CancellationReason.PAYMENT_DECLINED),
    WALLET_NOT_FOUND(CancellationReason.PAYMENT_DECLINED),
    PAYMENT_CLOSED(null);

    private final CancellationReason cancellationReason;

    PaymentDeclineReason(final CancellationReason cancellationReason) {
        this.cancellationReason = cancellationReason;
    }

    public Optional<CancellationReason> asCancellationReason() {
        return Optional.ofNullable(cancellationReason);
    }
}
