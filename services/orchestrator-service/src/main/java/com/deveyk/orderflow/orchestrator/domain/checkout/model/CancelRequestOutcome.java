package com.deveyk.orderflow.orchestrator.domain.checkout.model;

import java.util.Optional;

// CheckoutSaga.onCancelRequested'ın sonucu (checkout-saga.md §4). Kabul ve ret saga'yı değiştirir (geçmişe yazılır);
// ret ayrıca checkout.cancel.rejected ile duyurulur. Yok sayılan istek saga'yı değiştirmez.
public enum CancelRequestOutcome {

    ACCEPTED(null),
    IGNORED(null),
    REJECTED_ALREADY_CAPTURED(CancelRejectionReason.ALREADY_CAPTURED),
    REJECTED_ALREADY_COMPLETED(CancelRejectionReason.ALREADY_COMPLETED);

    private final CancelRejectionReason rejectionReason;

    CancelRequestOutcome(final CancelRejectionReason rejectionReason) {
        this.rejectionReason = rejectionReason;
    }

    public Optional<CancelRejectionReason> rejectionReason() {
        return Optional.ofNullable(rejectionReason);
    }
}
