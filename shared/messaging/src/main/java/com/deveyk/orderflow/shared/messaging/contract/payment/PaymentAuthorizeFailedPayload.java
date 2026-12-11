package com.deveyk.orderflow.shared.messaging.contract.payment;

import lombok.Builder;

import java.util.UUID;

// payment.authorize.failed. reason: INSUFFICIENT_FUNDS, WALLET_NOT_FOUND, PAYMENT_CLOSED (event-catalog.md §3).
@Builder
public record PaymentAuthorizeFailedPayload(UUID orderId, String reason) {

}
