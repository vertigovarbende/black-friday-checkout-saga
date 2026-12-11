package com.deveyk.orderflow.notification.adapter.out.persistence.notification;

import com.deveyk.orderflow.notification.domain.notification.model.Notification;

final class NotificationDomainToEntityMapper {

    private NotificationDomainToEntityMapper() {
    }

    static NotificationEntity toNewEntity(final Notification notification) {
        return NotificationEntity.builder()
                .id(notification.getId().value())
                .orderId(notification.getOrderId().value())
                .customerId(notification.getCustomerId().value())
                .type(notification.getType())
                .cancellationReason(notification.getCancellationReason().orElse(null))
                .rejectionReason(notification.getRejectionReason().orElse(null))
                .notifiedAt(notification.getNotifiedAt())
                .build();
    }
}
