package com.deveyk.orderflow.orchestrator.application.checkout.usecase;

import com.deveyk.orderflow.orchestrator.domain.checkout.exception.CheckoutSagaErrorCode;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.shared.application.UseCase;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;

// Süresi geçmiş saga'yı zamanlayıcı bulur (adım 5c) ve bunu çağırır; inbox yoktur.
public record ApplySagaTimeoutUseCase(OrderId orderId) implements UseCase {

    public ApplySagaTimeoutUseCase {

        if (orderId == null) {
            throw new DomainValidationException(CheckoutSagaErrorCode.SAGA_ID_REQUIRED);
        }

    }
}
