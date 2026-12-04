package com.deveyk.orderflow.orchestrator.adapter.in.web.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

// currentStep ve stepDeadline son durumlarda (ve takılmış saga'nın süresi) yok; cancellationReason sadece telafide ve
// iptalde. history geçmişin sırasıyla (checkout_saga_steps.seq).
@Builder
public record CheckoutSagaResponse(UUID orderId,
                                   UUID customerId,
                                   MoneyResponse totalAmount,
                                   String status,
                                   @JsonInclude(JsonInclude.Include.NON_NULL)
                                   String currentStep,
                                   boolean cancelRequested,
                                   @JsonInclude(JsonInclude.Include.NON_NULL)
                                   String cancellationReason,
                                   @JsonInclude(JsonInclude.Include.NON_NULL)
                                   Instant stepDeadline,
                                   int stepAttempts,
                                   Instant startedAt,
                                   Instant lastModifiedAt,
                                   List<SagaStepResponse> history) {
}
