package com.deveyk.orderflow.orchestrator.application.checkout.usecase;

import com.deveyk.orderflow.orchestrator.domain.checkout.exception.CheckoutSagaErrorCode;
import com.deveyk.orderflow.shared.application.UseCase;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;

// Zamanlayıcının taraması (checkout-saga.md §6): süresi geçmiş en fazla limit saga.
public record FindDueCheckoutSagasUseCase(int limit) implements UseCase {

    public FindDueCheckoutSagasUseCase {
        if (limit < 1) {
            throw new DomainValidationException(CheckoutSagaErrorCode.DUE_SAGA_LIMIT_MUST_BE_POSITIVE, String.valueOf(limit));
        }
    }
}
