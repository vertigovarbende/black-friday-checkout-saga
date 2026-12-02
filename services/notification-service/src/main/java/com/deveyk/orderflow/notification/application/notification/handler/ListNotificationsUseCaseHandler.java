package com.deveyk.orderflow.notification.application.notification.handler;

import com.deveyk.orderflow.notification.application.notification.port.NotificationReadPort;
import com.deveyk.orderflow.notification.application.notification.usecase.ListNotificationsUseCase;
import com.deveyk.orderflow.notification.domain.notification.model.Notification;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
@RequiredArgsConstructor
public class ListNotificationsUseCaseHandler implements UseCaseHandler<List<Notification>, ListNotificationsUseCase> {

    // Sayfalama yok; yük testlerinde demo müşterinin binlerce bildirimi olabilir, en yeni 50'si döner.
    static final int MAX_NOTIFICATIONS = 50;

    private final NotificationReadPort notificationReadPort;

    // readOnly → replica (ADR-0004).
    @Override
    @Transactional(readOnly = true)
    public List<Notification> handle(final ListNotificationsUseCase useCase) {
        return notificationReadPort.findLatestByCustomerId(useCase.customerId(), MAX_NOTIFICATIONS);
    }
}
