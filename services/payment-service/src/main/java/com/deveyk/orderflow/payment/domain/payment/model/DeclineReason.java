package com.deveyk.orderflow.payment.domain.payment.model;

// payment.authorize.failed'in sebepleri (event-catalog.md §3). PAYMENT_CLOSED saklanmaz: kapanmış (VOIDED) bir ödemeye
// gelen authorize isteğinin cevabıdır (checkout-saga.md §6).
public enum DeclineReason {

    WALLET_NOT_FOUND,
    INSUFFICIENT_FUNDS,
    PAYMENT_CLOSED
}
