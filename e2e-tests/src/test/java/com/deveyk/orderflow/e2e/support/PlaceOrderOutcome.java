package com.deveyk.orderflow.e2e.support;

import org.springframework.http.HttpStatus;

import java.util.UUID;

public record PlaceOrderOutcome(UUID customerId, int status, UUID orderId, String errorCode, String retryAfter) {

    public boolean isAccepted() {
        return status == HttpStatus.ACCEPTED.value();
    }

    public boolean isRejectedWith(final String code) {
        return code.equals(errorCode);
    }

}
