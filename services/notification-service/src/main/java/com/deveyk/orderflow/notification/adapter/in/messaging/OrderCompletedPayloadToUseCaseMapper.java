package com.deveyk.orderflow.notification.adapter.in.messaging;

import com.deveyk.orderflow.notification.application.notification.usecase.NotifyOrderCompletedUseCase;
import com.deveyk.orderflow.notification.domain.notification.model.CustomerId;
import com.deveyk.orderflow.notification.domain.notification.model.OrderId;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCompletedPayload;
import com.deveyk.orderflow.shared.messaging.exception.InvalidEventException;
import com.deveyk.orderflow.shared.messaging.exception.MessagingErrorCode;

// Bildirim için sadece sipariş ve müşteri gerekir; tutar ve completedAt okunmaz.
final class OrderCompletedPayloadToUseCaseMapper {

    private OrderCompletedPayloadToUseCaseMapper() {
    }

    static NotifyOrderCompletedUseCase toUseCase(final OrderCompletedPayload payload) {

        if (payload.orderId() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.orderId");
        }

        if (payload.customerId() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.customerId");
        }

        return new NotifyOrderCompletedUseCase(new OrderId(payload.orderId()), new CustomerId(payload.customerId()));
    }
}
