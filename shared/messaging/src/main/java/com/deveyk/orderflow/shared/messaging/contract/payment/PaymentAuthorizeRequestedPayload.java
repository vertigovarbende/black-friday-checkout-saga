package com.deveyk.orderflow.shared.messaging.contract.payment;

import com.deveyk.orderflow.shared.messaging.contract.MoneyAmount;
import lombok.Builder;

import java.util.UUID;

// Saga T3 (orchestrator → payment). amount siparişin toplamıdır; müşterinin cüzdanında bloke edilir.
@Builder
public record PaymentAuthorizeRequestedPayload(UUID orderId, UUID customerId, MoneyAmount amount) {

}
