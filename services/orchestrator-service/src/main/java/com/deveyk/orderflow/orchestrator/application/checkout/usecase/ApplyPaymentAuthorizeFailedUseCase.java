package com.deveyk.orderflow.orchestrator.application.checkout.usecase;

import com.deveyk.orderflow.orchestrator.domain.checkout.exception.CheckoutSagaErrorCode;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.PaymentDeclineReason;
import com.deveyk.orderflow.shared.application.UseCase;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;

import java.util.UUID;

// payment.authorize.failed (T3'ün cevabı); sebebin kuralları domain'de. messageId: cevabın eventId'si (adım geçmişine yazılır).
public record ApplyPaymentAuthorizeFailedUseCase(OrderId orderId, UUID messageId, PaymentDeclineReason reason) implements UseCase {

    public ApplyPaymentAuthorizeFailedUseCase {

        if (orderId == null) {
            throw new DomainValidationException(CheckoutSagaErrorCode.SAGA_ID_REQUIRED);
        }

    }
}
