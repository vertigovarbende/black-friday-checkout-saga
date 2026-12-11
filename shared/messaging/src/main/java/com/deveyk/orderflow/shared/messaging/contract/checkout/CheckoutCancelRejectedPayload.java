package com.deveyk.orderflow.shared.messaging.contract.checkout;

import lombok.Builder;

import java.util.UUID;

// İptal isteğinin reddi (orchestrator → notification). reason: ALREADY_CAPTURED, ALREADY_COMPLETED
// (event-catalog.md §3).
@Builder
public record CheckoutCancelRejectedPayload(UUID orderId,
                                            UUID customerId,
                                            String reason) {
}
