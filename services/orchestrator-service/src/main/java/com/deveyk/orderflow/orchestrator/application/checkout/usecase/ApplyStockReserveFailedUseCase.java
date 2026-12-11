package com.deveyk.orderflow.orchestrator.application.checkout.usecase;

import com.deveyk.orderflow.orchestrator.domain.checkout.exception.CheckoutSagaErrorCode;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.StockRejectionReason;
import com.deveyk.orderflow.shared.application.UseCase;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;

import java.util.UUID;

// stock.reserve.failed (T2'nin cevabı); sebebin kuralları domain'de. messageId: cevabın eventId'si (adım geçmişine yazılır).
public record ApplyStockReserveFailedUseCase(OrderId orderId, UUID messageId, StockRejectionReason reason) implements UseCase {

    public ApplyStockReserveFailedUseCase {

        if (orderId == null) {
            throw new DomainValidationException(CheckoutSagaErrorCode.SAGA_ID_REQUIRED);
        }

    }
}
