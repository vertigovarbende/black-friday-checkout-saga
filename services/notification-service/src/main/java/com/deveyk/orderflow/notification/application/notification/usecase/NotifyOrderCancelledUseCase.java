package com.deveyk.orderflow.notification.application.notification.usecase;

import com.deveyk.orderflow.notification.domain.notification.exception.NotificationErrorCode;
import com.deveyk.orderflow.notification.domain.notification.model.CancellationReason;
import com.deveyk.orderflow.notification.domain.notification.model.CustomerId;
import com.deveyk.orderflow.notification.domain.notification.model.OrderId;
import com.deveyk.orderflow.shared.application.UseCase;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;

// order.cancelled.
public record NotifyOrderCancelledUseCase(OrderId orderId, CustomerId customerId, CancellationReason reason) implements UseCase {

    public NotifyOrderCancelledUseCase {

        if (orderId == null) {
            throw new DomainValidationException(NotificationErrorCode.ORDER_REQUIRED);
        }

        if (customerId == null) {
            throw new DomainValidationException(NotificationErrorCode.CUSTOMER_REQUIRED);
        }

        if (reason == null) {
            throw new DomainValidationException(NotificationErrorCode.CANCELLATION_REASON_REQUIRED);
        }

    }
}
