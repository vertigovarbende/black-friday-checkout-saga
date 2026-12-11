package com.deveyk.orderflow.notification.adapter.in.web.mapper;

import com.deveyk.orderflow.notification.application.notification.usecase.ListNotificationsUseCase;
import com.deveyk.orderflow.notification.domain.notification.model.CustomerId;

import java.util.UUID;

public final class NotificationRequestToUseCaseMapper {

    private NotificationRequestToUseCaseMapper() {
    }

    public static ListNotificationsUseCase toListNotificationsUseCase(final UUID userId) {
        return new ListNotificationsUseCase(new CustomerId(userId));
    }
}
