package com.deveyk.orderflow.shared.messaging.contract.order;

import lombok.Builder;

import java.util.UUID;

// Telafi C1 (orchestrator → order). reason: INSUFFICIENT_STOCK, PRICE_CHANGED, UNKNOWN_PRODUCT, PAYMENT_DECLINED,
// SAGA_TIMEOUT, CUSTOMER_REQUESTED (event-catalog.md §3).
@Builder
public record OrderCancelRequestedPayload(UUID orderId, String reason) {

}
