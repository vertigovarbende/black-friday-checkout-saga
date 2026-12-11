package com.deveyk.orderflow.notification.adapter.in.web.mapper;

import com.deveyk.orderflow.notification.adapter.in.web.response.NotificationResponse;
import com.deveyk.orderflow.notification.domain.notification.model.Notification;

public final class NotificationToResponseMapper {

    private NotificationToResponseMapper() {
    }

    public static NotificationResponse toNotificationResponse(final Notification notification) {
        return NotificationResponse.builder()
                .notificationId(notification.getId().value())
                .orderId(notification.getOrderId().value())
                .type(notification.getType().name())
                .cancellationReason(notification.getCancellationReason().map(Enum::name).orElse(null))
                .rejectionReason(notification.getRejectionReason().map(Enum::name).orElse(null))
                .notifiedAt(notification.getNotifiedAt())
                .build();
    }
}
