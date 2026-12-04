package com.deveyk.orderflow.notification.domain.notification.model;

// Bildirimi doğuran sipariş olayı. checkout.cancel.rejected'ın bildirimi Faz 3 adım 9'da eklenir.
public enum NotificationType {

    ORDER_COMPLETED,
    ORDER_CANCELLED,
    CANCEL_REJECTED     // müşterinin iptal isteği reddedildi (checkout.cancel.rejected, adım 9)
}
