package com.deveyk.orderflow.notification.domain.notification.model;

import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;
import com.deveyk.orderflow.shared.domain.exception.SharedErrorCode;

import java.util.UUID;

// Bildirimin alıcısı: sipariş event'indeki müşteri; REST'te X-User-Id.
public record CustomerId(UUID value) {

    public CustomerId {
        if (value == null) {
            throw new DomainValidationException(SharedErrorCode.ID_REQUIRED, "CustomerId");
        }
    }
}
