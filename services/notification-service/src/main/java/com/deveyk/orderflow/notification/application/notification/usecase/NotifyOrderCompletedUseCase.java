package com.deveyk.orderflow.notification.application.notification.usecase;

import com.deveyk.orderflow.notification.domain.notification.exception.NotificationErrorCode;
import com.deveyk.orderflow.notification.domain.notification.model.CustomerId;
import com.deveyk.orderflow.notification.domain.notification.model.OrderId;
import com.deveyk.orderflow.shared.application.UseCase;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;

// order.completed.
public record NotifyOrderCompletedUseCase(OrderId orderId, CustomerId customerId) implements UseCase {

    public NotifyOrderCompletedUseCase {

        if (orderId == null) {
            throw new DomainValidationException(NotificationErrorCode.ORDER_REQUIRED);
        }

        if (customerId == null) {
            throw new DomainValidationException(NotificationErrorCode.CUSTOMER_REQUIRED);
        }

    }
}
