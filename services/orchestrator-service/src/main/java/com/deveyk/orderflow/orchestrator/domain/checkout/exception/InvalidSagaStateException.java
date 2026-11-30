package com.deveyk.orderflow.orchestrator.domain.checkout.exception;

import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSagaStep;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaStatus;
import com.deveyk.orderflow.shared.domain.exception.OrderflowInvalidStateException;

import java.io.Serial;

// Saga'nın beklemesi mümkün olmayan bir cevap: komutu hiç gönderilmemiş bir adımın cevabı ya da ileri akışta gelen
// "kapanmış" reddi (RESERVATION_CLOSED, PAYMENT_CLOSED). Retry yok, DLT + ERROR (checkout-saga.md §5).
public final class InvalidSagaStateException extends OrderflowInvalidStateException {

    @Serial
    private static final long serialVersionUID = 1L;

    // reply: cevaplanan adım, varsa ret sebebiyle ("T4", "T2 RESERVATION_CLOSED")
    public InvalidSagaStateException(final OrderId orderId, final SagaStatus status, final CheckoutSagaStep currentStep, final String reply) {
        super(CheckoutSagaErrorCode.INVALID_SAGA_STATE, orderId.value().toString(), status.name(),
                currentStep == null ? "-" : currentStep.name(), reply);
    }
}
