package com.deveyk.orderflow.notification.adapter.in.messaging;

import com.deveyk.orderflow.notification.application.notification.usecase.NotifyCancelRejectedUseCase;
import com.deveyk.orderflow.notification.domain.notification.model.CancelRejectionReason;
import com.deveyk.orderflow.notification.domain.notification.model.CustomerId;
import com.deveyk.orderflow.notification.domain.notification.model.OrderId;
import com.deveyk.orderflow.shared.messaging.contract.checkout.CheckoutCancelRejectedPayload;
import com.deveyk.orderflow.shared.messaging.exception.InvalidEventException;
import com.deveyk.orderflow.shared.messaging.exception.MessagingErrorCode;

// Bilinmeyen sebep MSG_003: retry'sız DLT (event-catalog.md §3).
final class CheckoutCancelRejectedPayloadToUseCaseMapper {

    private CheckoutCancelRejectedPayloadToUseCaseMapper() {
    }

    static NotifyCancelRejectedUseCase toUseCase(final CheckoutCancelRejectedPayload payload) {

        if (payload.orderId() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.orderId");
        }

        if (payload.customerId() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.customerId");
        }

        if (payload.reason() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.reason");
        }

        return new NotifyCancelRejectedUseCase(new OrderId(payload.orderId()), new CustomerId(payload.customerId()), toReason(payload.reason()));
    }

    private static CancelRejectionReason toReason(final String reason) {
        try {
            return CancelRejectionReason.valueOf(reason);
        } catch (final IllegalArgumentException e) {
            throw new InvalidEventException(MessagingErrorCode.INVALID_EVENT_FIELD, e, "payload.reason", reason);
        }
    }
}
