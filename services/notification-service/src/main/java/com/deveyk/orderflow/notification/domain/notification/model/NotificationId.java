package com.deveyk.orderflow.notification.domain.notification.model;

import com.deveyk.orderflow.shared.domain.UuidV7;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;
import com.deveyk.orderflow.shared.domain.exception.SharedErrorCode;

import java.util.UUID;

public record NotificationId(UUID value) {

    public NotificationId {
        if (value == null) {
            throw new DomainValidationException(SharedErrorCode.ID_REQUIRED, "NotificationId");
        }
    }

    public static NotificationId newId() {
        return new NotificationId(UuidV7.next());
    }
}
