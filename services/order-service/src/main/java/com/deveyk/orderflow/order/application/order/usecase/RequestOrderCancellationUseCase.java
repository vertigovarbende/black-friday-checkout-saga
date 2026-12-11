package com.deveyk.orderflow.order.application.order.usecase;

import com.deveyk.orderflow.order.domain.order.exception.OrderErrorCode;
import com.deveyk.orderflow.order.domain.order.model.CustomerId;
import com.deveyk.orderflow.order.domain.order.model.OrderId;
import com.deveyk.orderflow.shared.application.UseCase;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;

// Müşterinin iptal isteği: siparişi iptal etmez, saga'ya iletir (checkout-saga.md §4). CancelOrderUseCase saga'nın C1'i.
public record RequestOrderCancellationUseCase(OrderId orderId, CustomerId customerId) implements UseCase {

    public RequestOrderCancellationUseCase {

        if (orderId == null) {
            throw new DomainValidationException(OrderErrorCode.ORDER_ID_REQUIRED);
        }

        if (customerId == null) {
            throw new DomainValidationException(OrderErrorCode.CUSTOMER_REQUIRED);
        }
    }
}
