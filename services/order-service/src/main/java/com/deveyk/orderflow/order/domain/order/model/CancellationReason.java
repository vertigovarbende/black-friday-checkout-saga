package com.deveyk.orderflow.order.domain.order.model;

// order.cancel.requested / order.cancelled'daki sebepler (event-catalog.md §3); mesajda adıyla taşınır.
public enum CancellationReason {

    INSUFFICIENT_STOCK,
    PRICE_CHANGED,
    UNKNOWN_PRODUCT,
    PAYMENT_DECLINED,
    SAGA_TIMEOUT,
    CUSTOMER_REQUESTED
}
