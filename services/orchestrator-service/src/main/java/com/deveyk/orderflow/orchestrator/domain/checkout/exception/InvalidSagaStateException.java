package com.deveyk.orderflow.orchestrator.domain.checkout.exception;

import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSagaStep;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaStatus;
import com.deveyk.orderflow.shared.domain.exception.OrderflowInvalidStateException;

import java.io.Serial;

public final class InvalidSagaStateException extends OrderflowInvalidStateException {

    @Serial
    private static final long serialVersionUID = 1L;

    // reply: cevaplanan adım, varsa ret sebebiyle ("PAYMENT_CAPTURE", "STOCK_RESERVE RESERVATION_CLOSED")
    public InvalidSagaStateException(final OrderId orderId, final SagaStatus status, final CheckoutSagaStep currentStep, final String reply) {
        super(CheckoutSagaErrorCode.INVALID_SAGA_STATE, orderId.value().toString(), status.name(), currentStep == null ? "-" : currentStep.name(), reply);
    }
}
