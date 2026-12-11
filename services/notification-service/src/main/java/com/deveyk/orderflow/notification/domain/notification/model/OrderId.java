package com.deveyk.orderflow.notification.domain.notification.model;

import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;
import com.deveyk.orderflow.shared.domain.exception.SharedErrorCode;

import java.util.UUID;

// Siparişin kimliği; burada üretilmez, sipariş event'iyle gelir.
public record OrderId(UUID value) {

    public OrderId {
        if (value == null) {
            throw new DomainValidationException(SharedErrorCode.ID_REQUIRED, "OrderId");
        }
    }
}
