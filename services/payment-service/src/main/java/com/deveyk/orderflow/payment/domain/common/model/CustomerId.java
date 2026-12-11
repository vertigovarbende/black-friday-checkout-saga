package com.deveyk.orderflow.payment.domain.common.model;

import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;
import com.deveyk.orderflow.shared.domain.exception.SharedErrorCode;

import java.util.UUID;

// Müşterinin kimliği (X-User-Id). Cüzdan müşteriyle 1:1 olduğu için cüzdanın da kimliğidir.
public record CustomerId(UUID value) {

    public CustomerId {
        if (value == null) {
            throw new DomainValidationException(SharedErrorCode.ID_REQUIRED, "CustomerId");
        }
    }
}
