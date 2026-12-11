package com.deveyk.orderflow.notification.domain.notification.model;

// checkout.cancel.rejected'daki sebepler (event-catalog.md §3); mesajda adıyla taşınır.
public enum CancelRejectionReason {

    ALREADY_CAPTURED,
    ALREADY_COMPLETED
}
