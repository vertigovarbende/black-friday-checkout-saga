package com.deveyk.orderflow.notification.application.notification.usecase;

import com.deveyk.orderflow.notification.domain.notification.exception.NotificationErrorCode;
import com.deveyk.orderflow.notification.domain.notification.model.CancelRejectionReason;
import com.deveyk.orderflow.notification.domain.notification.model.CustomerId;
import com.deveyk.orderflow.notification.domain.notification.model.OrderId;
import com.deveyk.orderflow.shared.application.UseCase;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;

// checkout.cancel.rejected.
public record NotifyCancelRejectedUseCase(OrderId orderId, CustomerId customerId, CancelRejectionReason reason) implements UseCase {

    public NotifyCancelRejectedUseCase {

        if (orderId == null) {
            throw new DomainValidationException(NotificationErrorCode.ORDER_REQUIRED);
        }

        if (customerId == null) {
            throw new DomainValidationException(NotificationErrorCode.CUSTOMER_REQUIRED);
        }

        if (reason == null) {
            throw new DomainValidationException(NotificationErrorCode.REJECTION_REASON_REQUIRED);
        }

    }
}
