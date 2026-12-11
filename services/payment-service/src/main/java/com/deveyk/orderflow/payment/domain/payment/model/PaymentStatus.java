package com.deveyk.orderflow.payment.domain.payment.model;

// AUTHORIZED → CAPTURED | VOIDED; DECLINED baştan son durumdur (ADR-0008). PENDING yok: istek tek transaction'da
// sonuçlanır, kayıt AUTHORIZED ya da DECLINED doğar.
public enum PaymentStatus {

    AUTHORIZED,
    CAPTURED,
    VOIDED,
    DECLINED;

    public boolean canTransitionTo(final PaymentStatus target) {
        return switch (this) {
            case AUTHORIZED -> target == CAPTURED || target == VOIDED;
            case CAPTURED, VOIDED, DECLINED -> false;
        };
    }
}
