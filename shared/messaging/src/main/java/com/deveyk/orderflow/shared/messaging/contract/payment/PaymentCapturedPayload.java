package com.deveyk.orderflow.shared.messaging.contract.payment;

import com.deveyk.orderflow.shared.messaging.contract.MoneyAmount;
import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

// payment.captured: saga'nın dönüşü olmayan adımının cevabı (T4). feed-service de dinler (Faz 4).
@Builder
public record PaymentCapturedPayload(UUID orderId, MoneyAmount amount, Instant capturedAt) {

}
