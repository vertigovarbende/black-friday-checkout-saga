package com.deveyk.orderflow.orchestrator.domain.common.model;

import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;
import com.deveyk.orderflow.shared.domain.exception.SharedErrorCode;

import java.util.UUID;

// Siparişi veren müşteri; order.created ile gelir, T3'te ödemeye taşınır.
public record CustomerId(UUID value) {

    public CustomerId {
        if (value == null) {
            throw new DomainValidationException(SharedErrorCode.ID_REQUIRED, "CustomerId");
        }
    }
}
