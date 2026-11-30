package com.deveyk.orderflow.orchestrator.domain.checkout.model;

import com.deveyk.orderflow.orchestrator.domain.checkout.exception.CheckoutSagaErrorCode;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;

import java.time.Instant;
import java.util.UUID;

// Adım geçmişinin bir satırı (08 §11); değişmez, silinmez. messageId: kaydı tetikleyen mesajın eventId'si (komutun
// gönderilmesi ve timeout'ta yok). failureCode: sadece FAILED'da; ret sebebi ya da SAGA_TIMEOUT.
public record SagaStepRecord(CheckoutSagaStep step,
                             SagaStepStatus status,
                             UUID messageId,
                             String failureCode,
                             Instant occurredAt) {

    public SagaStepRecord {

        if (step == null) {
            throw new DomainValidationException(CheckoutSagaErrorCode.STEP_RECORD_FIELD_REQUIRED, "step");
        }

        if (status == null) {
            throw new DomainValidationException(CheckoutSagaErrorCode.STEP_RECORD_FIELD_REQUIRED, "status");
        }

        if (occurredAt == null) {
            throw new DomainValidationException(CheckoutSagaErrorCode.STEP_RECORD_FIELD_REQUIRED, "occurredAt");
        }

        final boolean hasFailureCode = failureCode != null && !failureCode.isBlank();
        if (status == SagaStepStatus.FAILED && !hasFailureCode) {
            throw new DomainValidationException(CheckoutSagaErrorCode.FAILURE_CODE_REQUIRED, step.name());
        }

        if (status != SagaStepStatus.FAILED && failureCode != null) {
            throw new DomainValidationException(CheckoutSagaErrorCode.FAILURE_CODE_NOT_ALLOWED, status.name());
        }
    }

    public static SagaStepRecord started(final CheckoutSagaStep step, final Instant now) {
        return new SagaStepRecord(step, SagaStepStatus.STARTED, null, null, now);
    }

    public static SagaStepRecord succeeded(final CheckoutSagaStep step, final UUID messageId, final Instant now) {
        return new SagaStepRecord(step, SagaStepStatus.SUCCEEDED, messageId, null, now);
    }

    public static SagaStepRecord failed(final CheckoutSagaStep step, final UUID messageId, final String failureCode, final Instant now) {
        return new SagaStepRecord(step, SagaStepStatus.FAILED, messageId, failureCode, now);
    }

    // Adımdan çıkar; ayrı saklanmaz.
    public SagaDirection direction() {
        return step.direction();
    }
}
