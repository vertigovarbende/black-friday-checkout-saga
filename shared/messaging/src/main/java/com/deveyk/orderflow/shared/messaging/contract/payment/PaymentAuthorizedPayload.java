package com.deveyk.orderflow.shared.messaging.contract.payment;

import com.deveyk.orderflow.shared.messaging.contract.MoneyAmount;
import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

// payment.authorized (event-catalog.md §2.3). authorizedAt blokenin konduğu an; yeniden yayında da aynı kalır.
@Builder
public record PaymentAuthorizedPayload(UUID orderId, MoneyAmount amount, Instant authorizedAt) {

}
