package com.deveyk.orderflow.notification.application.notification.handler;

import com.deveyk.orderflow.notification.application.notification.port.NotificationReadPort;
import com.deveyk.orderflow.notification.application.notification.port.NotificationSavePort;
import com.deveyk.orderflow.notification.application.notification.port.NotificationSenderPort;
import com.deveyk.orderflow.notification.application.notification.usecase.NotifyCancelRejectedUseCase;
import com.deveyk.orderflow.notification.domain.notification.model.Notification;
import com.deveyk.orderflow.notification.domain.notification.model.NotificationType;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Optional;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotifyCancelRejectedUseCaseHandler implements UseCaseHandler<Notification, NotifyCancelRejectedUseCase> {

    private final NotificationReadPort notificationReadPort;
    private final NotificationSavePort notificationSavePort;
    private final NotificationSenderPort notificationSenderPort;
    private final Clock clock;

    // Sipariş başına bir ret bildirimi: müşteri iptali tekrar isterse orchestrator yeni bir ret yayınlar (yeni eventId);
    // inbox onu geçirir, ikinci bildirim burada engellenir.
    @Override
    @Transactional
    public Notification handle(final NotifyCancelRejectedUseCase useCase) {

        final Optional<Notification> existing = notificationReadPort.findByOrderIdAndType(useCase.orderId(), NotificationType.CANCEL_REJECTED);

        if (existing.isPresent()) {
            log.info("Notification already sent, skipped orderId={} type={}", useCase.orderId().value(), NotificationType.CANCEL_REJECTED);
            return existing.get();
        }

        final Notification notification = Notification.cancelRejected(useCase.orderId(), useCase.customerId(), useCase.reason(), clock.instant());
        notificationSavePort.create(notification);
        notificationSenderPort.send(notification);

        log.info("Notification recorded orderId={} type={} reason={}", useCase.orderId().value(), NotificationType.CANCEL_REJECTED, useCase.reason());
        return notification;
    }
}
