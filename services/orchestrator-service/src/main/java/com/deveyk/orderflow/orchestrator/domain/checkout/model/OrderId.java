package com.deveyk.orderflow.orchestrator.domain.checkout.model;

import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;
import com.deveyk.orderflow.shared.domain.exception.SharedErrorCode;

import java.util.UUID;

// Siparişin kimliği; saga siparişle 1:1 olduğu için onun kimliğidir (event-catalog.md §1).
public record OrderId(UUID value) {

    public OrderId {
        if (value == null) {
            throw new DomainValidationException(SharedErrorCode.ID_REQUIRED, "OrderId");
        }
    }
}
