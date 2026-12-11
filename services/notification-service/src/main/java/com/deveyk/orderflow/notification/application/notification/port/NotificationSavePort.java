package com.deveyk.orderflow.notification.application.notification.port;

import com.deveyk.orderflow.notification.domain.notification.model.Notification;

public interface NotificationSavePort {

    // Aynı sipariş ve tip için ikinci kayıt unique'e takılır (DataIntegrityViolationException).
    void create(Notification notification);
}
