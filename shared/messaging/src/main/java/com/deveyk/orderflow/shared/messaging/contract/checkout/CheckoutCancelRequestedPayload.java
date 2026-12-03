package com.deveyk.orderflow.shared.messaging.contract.checkout;

import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

// Müşterinin iptal isteği (order-service → orchestrator). Saga'ya giden tek komut ki orchestrator'dan çıkmaz
// (event-catalog.md §1, checkout-saga.md §4).
@Builder
public record CheckoutCancelRequestedPayload(UUID orderId,
                                             UUID customerId,
                                             Instant requestedAt) {
}
