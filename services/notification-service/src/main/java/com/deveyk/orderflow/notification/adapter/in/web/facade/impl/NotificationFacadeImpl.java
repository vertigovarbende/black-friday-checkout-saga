package com.deveyk.orderflow.notification.adapter.in.web.facade.impl;

import com.deveyk.orderflow.notification.adapter.in.web.facade.NotificationFacade;
import com.deveyk.orderflow.notification.adapter.in.web.mapper.NotificationRequestToUseCaseMapper;
import com.deveyk.orderflow.notification.adapter.in.web.mapper.NotificationToResponseMapper;
import com.deveyk.orderflow.notification.adapter.in.web.response.NotificationResponse;
import com.deveyk.orderflow.notification.application.notification.usecase.ListNotificationsUseCase;
import com.deveyk.orderflow.notification.domain.notification.model.Notification;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
class NotificationFacadeImpl implements NotificationFacade {

    private final UseCaseHandler<List<Notification>, ListNotificationsUseCase> listNotificationsUseCaseHandler;

    @Override
    public List<NotificationResponse> listNotifications(final UUID userId) {
        return listNotificationsUseCaseHandler.handle(NotificationRequestToUseCaseMapper.toListNotificationsUseCase(userId)).stream()
                .map(NotificationToResponseMapper::toNotificationResponse)
                .toList();
    }
}
