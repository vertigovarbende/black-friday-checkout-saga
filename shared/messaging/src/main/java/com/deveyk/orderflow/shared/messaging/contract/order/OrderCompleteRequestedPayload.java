package com.deveyk.orderflow.shared.messaging.contract.order;

import lombok.Builder;

import java.util.UUID;

// Saga T5 (orchestrator → order): ödeme alındı, sipariş tamamlanır.
@Builder
public record OrderCompleteRequestedPayload(UUID orderId) {

}
