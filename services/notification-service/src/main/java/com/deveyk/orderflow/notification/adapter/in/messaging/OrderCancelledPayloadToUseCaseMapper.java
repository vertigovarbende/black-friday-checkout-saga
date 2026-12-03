package com.deveyk.orderflow.notification.adapter.in.messaging;

import com.deveyk.orderflow.notification.application.notification.usecase.NotifyOrderCancelledUseCase;
import com.deveyk.orderflow.notification.domain.notification.model.CancellationReason;
import com.deveyk.orderflow.notification.domain.notification.model.CustomerId;
import com.deveyk.orderflow.notification.domain.notification.model.OrderId;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCancelledPayload;
import com.deveyk.orderflow.shared.messaging.exception.InvalidEventException;
import com.deveyk.orderflow.shared.messaging.exception.MessagingErrorCode;

// Bilinmeyen sebep MSG_003: retry'sız DLT (event-catalog.md §3). cancelledAt okunmaz.
final class OrderCancelledPayloadToUseCaseMapper {

    private OrderCancelledPayloadToUseCaseMapper() {
    }

    static NotifyOrderCancelledUseCase toUseCase(final OrderCancelledPayload payload) {

        if (payload.orderId() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.orderId");
        }

        if (payload.customerId() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.customerId");
        }

        if (payload.reason() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.reason");
        }

        return new NotifyOrderCancelledUseCase(new OrderId(payload.orderId()), new CustomerId(payload.customerId()), toReason(payload.reason()));
    }

    private static CancellationReason toReason(final String reason) {
        try {
            return CancellationReason.valueOf(reason);
        } catch (final IllegalArgumentException e) {
            throw new InvalidEventException(MessagingErrorCode.INVALID_EVENT_FIELD, e, "payload.reason", reason);
        }
    }
}
