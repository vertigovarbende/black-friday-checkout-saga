package com.deveyk.orderflow.notification.adapter.out.sender;

import com.deveyk.orderflow.notification.application.notification.port.NotificationSenderPort;
import com.deveyk.orderflow.notification.domain.notification.model.Notification;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

// Gönderimin şimdiki hali: bildirim log'a yazılır, gerçek kanal yok. Bu yüzden kayıtla aynı transaction'da
// çağrılması güvenli; SMTP gelince gönderim commit'ten sonraya taşınır (ROADMAP Faz 5, adım 7c).
@Slf4j
@Component
class NotificationSenderAdapter implements NotificationSenderPort {

    @Override
    public void send(final Notification notification) {
        log.info("Notification sent channel=log customerId={} orderId={} text=\"{}\"",
                notification.getCustomerId().value(), notification.getOrderId().value(), text(notification));
    }

    private static String text(final Notification notification) {
        return switch (notification.getType()) {
            case ORDER_COMPLETED -> "Your order has been completed.";
            case ORDER_CANCELLED -> "Your order has been cancelled: " + notification.getCancellationReason().orElseThrow() + ".";
            case CANCEL_REJECTED -> "Your cancellation request was rejected: " + notification.getRejectionReason().orElseThrow() + ".";
        };
    }
}
