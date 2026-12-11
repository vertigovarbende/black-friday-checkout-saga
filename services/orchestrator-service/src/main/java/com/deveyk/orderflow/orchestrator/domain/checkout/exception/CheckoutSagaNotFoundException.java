package com.deveyk.orderflow.orchestrator.domain.checkout.exception;

import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.shared.domain.exception.OrderflowResourceNotFoundException;

import java.io.Serial;

// Cevap saga'dan önce gelemez (komutu saga gönderir); not-found kısa retry'ı yarışları karşılar (ADR-0010).
public final class CheckoutSagaNotFoundException extends OrderflowResourceNotFoundException {

    @Serial
    private static final long serialVersionUID = 1L;

    public CheckoutSagaNotFoundException(final OrderId orderId) {
        super(CheckoutSagaErrorCode.SAGA_NOT_FOUND, orderId.value().toString());
    }
}
