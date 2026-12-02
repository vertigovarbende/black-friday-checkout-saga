package com.deveyk.orderflow.notification.application.notification.handler;

import com.deveyk.orderflow.notification.application.notification.port.NotificationReadPort;
import com.deveyk.orderflow.notification.application.notification.port.NotificationSavePort;
import com.deveyk.orderflow.notification.application.notification.port.NotificationSenderPort;
import com.deveyk.orderflow.notification.application.notification.usecase.NotifyOrderCompletedUseCase;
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
public class NotifyOrderCompletedUseCaseHandler implements UseCaseHandler<Notification, NotifyOrderCompletedUseCase> {

    private final NotificationReadPort notificationReadPort;
    private final NotificationSavePort notificationSavePort;
    private final NotificationSenderPort notificationSenderPort;
    private final Clock clock;

    // Sipariş başına bir bildirim: order.completed yeni eventId ile yeniden gelirse (checkout-saga.md §5) inbox onu
    // geçirir; ikinci bildirim burada engellenir. Gönderim kayıtla aynı transaction'da, şimdilik sadece log.
    @Override
    @Transactional
    public Notification handle(final NotifyOrderCompletedUseCase useCase) {

        final Optional<Notification> existing = notificationReadPort.findByOrderIdAndType(useCase.orderId(), NotificationType.ORDER_COMPLETED);

        if (existing.isPresent()) {
            log.info("Notification already sent, skipped orderId={} type={}", useCase.orderId().value(), NotificationType.ORDER_COMPLETED);
            return existing.get();
        }

        final Notification notification = Notification.orderCompleted(useCase.orderId(), useCase.customerId(), clock.instant());
        notificationSavePort.create(notification);
        notificationSenderPort.send(notification);

        log.info("Notification recorded orderId={} type={}", useCase.orderId().value(), NotificationType.ORDER_COMPLETED);
        return notification;
    }
}
