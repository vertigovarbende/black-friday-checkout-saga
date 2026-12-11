package com.deveyk.orderflow.e2e.support.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;
import java.util.UUID;

// orchestrator-service: GET /api/v1/checkout-sagas/{orderId}
@JsonIgnoreProperties(ignoreUnknown = true)
public record CheckoutSagaResponse(UUID orderId,
                                   String status,
                                   String currentStep,
                                   boolean cancelRequested,
                                   String cancellationReason,
                                   List<SagaStepResponse> history) {

    // Saga ileri yönde bu adımda, cevabını bekliyor.
    public boolean isAt(final String step) {
        return "RUNNING".equals(status) && step.equals(currentStep);
    }

    // Geçmişte bu adımın bu hata koduyla başarısız kaydı var mı (ör. CANCEL_REQUEST / ALREADY_CAPTURED)?
    public boolean hasFailedStep(final String step, final String failureCode) {
        return history.stream().anyMatch(record -> step.equals(record.step()) && failureCode.equals(record.failureCode()));
    }
}
