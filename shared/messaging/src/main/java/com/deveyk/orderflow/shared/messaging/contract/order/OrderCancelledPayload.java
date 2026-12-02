package com.deveyk.orderflow.shared.messaging.contract.order;

import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

// Siparişin son durumu (order-service, saga C1'den sonra). reason: INSUFFICIENT_STOCK, PRICE_CHANGED, UNKNOWN_PRODUCT,
// PAYMENT_DECLINED, SAGA_TIMEOUT, CUSTOMER_REQUESTED (event-catalog.md §3). orchestrator ve notification dinler.
@Builder
public record OrderCancelledPayload(UUID orderId,
                                    UUID customerId,
                                    String reason,
                                    Instant cancelledAt) {
}
