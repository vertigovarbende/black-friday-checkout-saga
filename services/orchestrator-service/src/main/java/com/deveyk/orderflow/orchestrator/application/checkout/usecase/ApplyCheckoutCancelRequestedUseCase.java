package com.deveyk.orderflow.orchestrator.application.checkout.usecase;

import com.deveyk.orderflow.orchestrator.domain.checkout.exception.CheckoutSagaErrorCode;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.shared.application.UseCase;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;

import java.util.UUID;

// checkout.cancel.requested (müşterinin iptal isteği, checkout-saga.md §4). messageId: isteğin eventId'si (adım
// geçmişine yazılır).
public record ApplyCheckoutCancelRequestedUseCase(OrderId orderId, UUID messageId) implements UseCase {

    public ApplyCheckoutCancelRequestedUseCase {

        if (orderId == null) {
            throw new DomainValidationException(CheckoutSagaErrorCode.SAGA_ID_REQUIRED);
        }

    }
}
