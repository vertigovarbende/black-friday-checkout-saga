package com.deveyk.orderflow.order.application.order.usecase;

import com.deveyk.orderflow.order.domain.order.exception.OrderErrorCode;
import com.deveyk.orderflow.order.domain.order.model.CancellationReason;
import com.deveyk.orderflow.order.domain.order.model.OrderId;
import com.deveyk.orderflow.shared.application.UseCase;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;

// Saga telafisi C1: order.cancel.requested.
public record CancelOrderUseCase(OrderId orderId, CancellationReason reason) implements UseCase {

    public CancelOrderUseCase {

        if (orderId == null) {
            throw new DomainValidationException(OrderErrorCode.ORDER_ID_REQUIRED);
        }

        if (reason == null) {
            throw new DomainValidationException(OrderErrorCode.CANCELLATION_REASON_REQUIRED);
        }

    }
}
