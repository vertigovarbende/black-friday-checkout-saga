package com.deveyk.orderflow.orchestrator.adapter.in.web.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

// Adım geçmişinin bir satırı (08 §11). label belgenin numarası (T1…T5, C1…C3, CR). messageId komutun gönderilmesinde ve
// timeout'ta yok; failureCode sadece FAILED'da.
@Builder
public record SagaStepResponse(String step,
                               String label,
                               String status,
                               @JsonInclude(JsonInclude.Include.NON_NULL)
                               UUID messageId,
                               @JsonInclude(JsonInclude.Include.NON_NULL)
                               String failureCode,
                               Instant occurredAt) {
}
