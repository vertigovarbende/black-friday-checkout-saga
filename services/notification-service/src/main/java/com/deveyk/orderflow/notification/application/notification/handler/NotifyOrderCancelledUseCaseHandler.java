package com.deveyk.orderflow.notification.application.notification.handler;

import com.deveyk.orderflow.notification.application.notification.port.NotificationReadPort;
import com.deveyk.orderflow.notification.application.notification.port.NotificationSavePort;
import com.deveyk.orderflow.notification.application.notification.port.NotificationSenderPort;
import com.deveyk.orderflow.notification.application.notification.usecase.NotifyOrderCancelledUseCase;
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
public class NotifyOrderCancelledUseCaseHandler implements UseCaseHandler<Notification, NotifyOrderCancelledUseCase> {

    private final NotificationReadPort notificationReadPort;
    private final NotificationSavePort notificationSavePort;
    private final NotificationSenderPort notificationSenderPort;
    private final Clock clock;

    // Sipariş başına bir bildirim: order.cancelled yeni eventId ile yeniden gelirse (checkout-saga.md §5) inbox onu
    // geçirir; ikinci bildirim burada engellenir. Gönderim kayıtla aynı transaction'da, şimdilik sadece log.
    @Override
    @Transactional
    public Notification handle(final NotifyOrderCancelledUseCase useCase) {

        final Optional<Notification> existing = notificationReadPort.findByOrderIdAndType(useCase.orderId(), NotificationType.ORDER_CANCELLED);

        if (existing.isPresent()) {
            log.info("Notification already sent, skipped orderId={} type={}", useCase.orderId().value(), NotificationType.ORDER_CANCELLED);
            return existing.get();
        }

        final Notification notification = Notification.orderCancelled(useCase.orderId(), useCase.customerId(), useCase.reason(), clock.instant());
        notificationSavePort.create(notification);
        notificationSenderPort.send(notification);

        log.info("Notification recorded orderId={} type={} reason={}", useCase.orderId().value(), NotificationType.ORDER_CANCELLED, useCase.reason());
        return notification;
    }
}
