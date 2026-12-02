package com.deveyk.orderflow.order.adapter.in.messaging;

import com.deveyk.orderflow.order.application.order.usecase.CompleteOrderUseCase;
import com.deveyk.orderflow.order.domain.order.model.OrderId;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCompleteRequestedPayload;
import com.deveyk.orderflow.shared.messaging.exception.InvalidEventException;
import com.deveyk.orderflow.shared.messaging.exception.MessagingErrorCode;

final class OrderCompleteRequestedPayloadToUseCaseMapper {

    private OrderCompleteRequestedPayloadToUseCaseMapper() {
    }

    static CompleteOrderUseCase toUseCase(final OrderCompleteRequestedPayload payload) {

        if (payload.orderId() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.orderId");
        }

        return new CompleteOrderUseCase(new OrderId(payload.orderId()));
    }
}
