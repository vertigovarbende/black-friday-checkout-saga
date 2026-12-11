package com.deveyk.orderflow.shared.messaging.contract.payment;

import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

// payment.voided (telafi C3). Kapanış kaydının cevabı da budur.
@Builder
public record PaymentVoidedPayload(UUID orderId, Instant voidedAt) {

}
