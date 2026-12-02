package com.deveyk.orderflow.order.adapter.in.messaging;

import com.deveyk.orderflow.order.application.order.usecase.CancelOrderUseCase;
import com.deveyk.orderflow.order.domain.order.model.CancellationReason;
import com.deveyk.orderflow.order.domain.order.model.OrderId;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCancelRequestedPayload;
import com.deveyk.orderflow.shared.messaging.exception.InvalidEventException;
import com.deveyk.orderflow.shared.messaging.exception.MessagingErrorCode;

final class OrderCancelRequestedPayloadToUseCaseMapper {

    private OrderCancelRequestedPayloadToUseCaseMapper() {
    }

    // Bilinmeyen sebep MSG_003: retry'sız DLT (event-catalog.md §3).
    static CancelOrderUseCase toUseCase(final OrderCancelRequestedPayload payload) {

        if (payload.orderId() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.orderId");
        }

        if (payload.reason() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.reason");
        }

        return new CancelOrderUseCase(new OrderId(payload.orderId()), toReason(payload.reason()));
    }

    private static CancellationReason toReason(final String reason) {
        try {
            return CancellationReason.valueOf(reason);
        } catch (final IllegalArgumentException e) {
            throw new InvalidEventException(MessagingErrorCode.INVALID_EVENT_FIELD, e, "payload.reason", reason);
        }
    }
}
