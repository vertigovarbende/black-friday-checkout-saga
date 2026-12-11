package com.deveyk.orderflow.orchestrator.domain.checkout.model;

// order.cancel.requested'ın sebepleri (event-catalog.md §3). CUSTOMER_REQUESTED müşteri iptaliyle gelir (adım 9).
public enum CancellationReason {

    INSUFFICIENT_STOCK,
    PRICE_CHANGED,
    UNKNOWN_PRODUCT,
    PAYMENT_DECLINED,
    SAGA_TIMEOUT,
    CUSTOMER_REQUESTED
}
