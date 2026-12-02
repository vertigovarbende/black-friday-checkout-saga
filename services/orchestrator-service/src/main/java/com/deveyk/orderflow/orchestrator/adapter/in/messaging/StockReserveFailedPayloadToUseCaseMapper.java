package com.deveyk.orderflow.orchestrator.adapter.in.messaging;

import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyStockReserveFailedUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.StockRejectionReason;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.stock.StockReserveFailedPayload;
import com.deveyk.orderflow.shared.messaging.exception.InvalidEventException;
import com.deveyk.orderflow.shared.messaging.exception.MessagingErrorCode;

// Sebep metin olarak gelir, burada StockRejectionReason'a çevrilir; bilinmeyen sebep bozuk mesajdır (MSG_003 → retry yok, DLT).
// Sebebin saga'daki anlamı (iptal sebebi, *_CLOSED) domain'de. productId okunmaz: saga onu saklamaz.
final class StockReserveFailedPayloadToUseCaseMapper {

    private StockReserveFailedPayloadToUseCaseMapper() {
    }

    static ApplyStockReserveFailedUseCase toUseCase(final OrderflowEvent<StockReserveFailedPayload> event) {

        final StockReserveFailedPayload payload = event.payload();

        if (payload.orderId() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.orderId");
        }

        if (payload.reason() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.reason");
        }

        return new ApplyStockReserveFailedUseCase(new OrderId(payload.orderId()), event.metadata().eventId(), toReason(payload.reason()));
    }

    private static StockRejectionReason toReason(final String reason) {
        try {
            return StockRejectionReason.valueOf(reason);
        } catch (final IllegalArgumentException e) {
            throw new InvalidEventException(MessagingErrorCode.INVALID_EVENT_FIELD, e, "payload.reason", reason);
        }
    }
}
