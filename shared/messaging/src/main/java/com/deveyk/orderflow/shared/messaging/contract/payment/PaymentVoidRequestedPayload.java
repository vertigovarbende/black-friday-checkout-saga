package com.deveyk.orderflow.shared.messaging.contract.payment;

import lombok.Builder;

import java.util.UUID;

// Telafi C3 (orchestrator → payment).
@Builder
public record PaymentVoidRequestedPayload(UUID orderId) {

}
