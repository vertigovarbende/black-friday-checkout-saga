package com.deveyk.orderflow.notification.application.notification.usecase;

import com.deveyk.orderflow.notification.domain.notification.exception.NotificationErrorCode;
import com.deveyk.orderflow.notification.domain.notification.model.CustomerId;
import com.deveyk.orderflow.shared.application.UseCase;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;

public record ListNotificationsUseCase(CustomerId customerId) implements UseCase {

    public ListNotificationsUseCase {

        if (customerId == null) {
            throw new DomainValidationException(NotificationErrorCode.CUSTOMER_REQUIRED);
        }

    }
}
