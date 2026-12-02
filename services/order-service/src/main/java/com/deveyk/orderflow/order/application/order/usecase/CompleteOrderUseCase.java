package com.deveyk.orderflow.order.application.order.usecase;

import com.deveyk.orderflow.order.domain.order.exception.OrderErrorCode;
import com.deveyk.orderflow.order.domain.order.model.OrderId;
import com.deveyk.orderflow.shared.application.UseCase;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;

// Saga T5: order.complete.requested.
public record CompleteOrderUseCase(OrderId orderId) implements UseCase {

    public CompleteOrderUseCase {

        if (orderId == null) {
            throw new DomainValidationException(OrderErrorCode.ORDER_ID_REQUIRED);
        }

    }
}
