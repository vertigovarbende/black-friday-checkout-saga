package com.deveyk.orderflow.shared.messaging.contract.payment;

import lombok.Builder;

import java.util.UUID;

// Saga T4 (orchestrator → payment): dönüşü olmayan nokta.
@Builder
public record PaymentCaptureRequestedPayload(UUID orderId) {

}
