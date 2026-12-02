package com.deveyk.orderflow.notification.application.notification.port;

import com.deveyk.orderflow.notification.domain.notification.model.Notification;

// Bildirimin müşteriye gönderimi. Şimdilik log (gerçek kanal yok); SMTP + Mailpit ve commit'ten sonra gönderim
// ROADMAP Faz 5'te (adım 7c).
public interface NotificationSenderPort {

    void send(Notification notification);
}
