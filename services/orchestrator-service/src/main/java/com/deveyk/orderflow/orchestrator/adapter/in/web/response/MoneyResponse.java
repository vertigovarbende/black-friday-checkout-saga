package com.deveyk.orderflow.orchestrator.adapter.in.web.response;

import lombok.Builder;

// Tutar string: ölçek korunur (514.80).
@Builder
public record MoneyResponse(String amount, String currency) {
}
