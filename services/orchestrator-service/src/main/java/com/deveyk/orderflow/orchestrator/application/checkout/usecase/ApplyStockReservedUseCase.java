package com.deveyk.orderflow.orchestrator.application.checkout.usecase;

import com.deveyk.orderflow.orchestrator.domain.checkout.exception.CheckoutSagaErrorCode;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.shared.application.UseCase;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;

import java.util.UUID;

// stock.reserved (T2'nin cevabı). messageId: cevabın eventId'si (adım geçmişine yazılır).
public record ApplyStockReservedUseCase(OrderId orderId, UUID messageId) implements UseCase {

    public ApplyStockReservedUseCase {

        if (orderId == null) {
            throw new DomainValidationException(CheckoutSagaErrorCode.SAGA_ID_REQUIRED);
        }

    }
}
