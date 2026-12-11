package com.deveyk.orderflow.notification.adapter.out.persistence.notification;

import com.deveyk.orderflow.notification.domain.notification.model.CustomerId;
import com.deveyk.orderflow.notification.domain.notification.model.Notification;
import com.deveyk.orderflow.notification.domain.notification.model.NotificationId;
import com.deveyk.orderflow.notification.domain.notification.model.OrderId;

final class NotificationEntityToDomainMapper {

    private NotificationEntityToDomainMapper() {
    }

    static Notification toDomain(final NotificationEntity entity) {
        return Notification.rehydrate()
                .id(new NotificationId(entity.getId()))
                .orderId(new OrderId(entity.getOrderId()))
                .customerId(new CustomerId(entity.getCustomerId()))
                .type(entity.getType())
                .cancellationReason(entity.getCancellationReason())
                .rejectionReason(entity.getRejectionReason())
                .notifiedAt(entity.getNotifiedAt())
                .version(entity.getVersion())
                .build();
    }
}
