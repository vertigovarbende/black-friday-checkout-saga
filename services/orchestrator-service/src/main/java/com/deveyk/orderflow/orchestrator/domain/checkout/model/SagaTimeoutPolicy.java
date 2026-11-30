package com.deveyk.orderflow.orchestrator.domain.checkout.model;

import com.deveyk.orderflow.orchestrator.domain.checkout.exception.CheckoutSagaErrorCode;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;

import java.time.Duration;
import java.time.Instant;

// orderflow.saga.step-timeout (30 s) ve orderflow.saga.max-step-attempts (5); checkout-saga.md §6.
public record SagaTimeoutPolicy(Duration stepTimeout, int maxStepAttempts) {

    public SagaTimeoutPolicy {

        if (stepTimeout == null || stepTimeout.isZero() || stepTimeout.isNegative()) {
            throw new DomainValidationException(CheckoutSagaErrorCode.STEP_TIMEOUT_MUST_BE_POSITIVE, String.valueOf(stepTimeout));
        }

        if (maxStepAttempts < 1) {
            throw new DomainValidationException(CheckoutSagaErrorCode.MAX_STEP_ATTEMPTS_MUST_BE_POSITIVE, String.valueOf(maxStepAttempts));
        }
    }

    public Instant deadlineFrom(final Instant now) {
        return now.plus(stepTimeout);
    }
}
