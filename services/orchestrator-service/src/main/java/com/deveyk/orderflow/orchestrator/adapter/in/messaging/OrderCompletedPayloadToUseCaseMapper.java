package com.deveyk.orderflow.orchestrator.adapter.in.messaging;

import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyOrderCompletedUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCompletedPayload;
import com.deveyk.orderflow.shared.messaging.exception.InvalidEventException;
import com.deveyk.orderflow.shared.messaging.exception.MessagingErrorCode;

// Saga sadece siparişi ve mesajın kimliğini (geçmişe yazılan messageId) kullanır; payload'ın diğer alanları okunmaz.
final class OrderCompletedPayloadToUseCaseMapper {

    private OrderCompletedPayloadToUseCaseMapper() {
    }

    static ApplyOrderCompletedUseCase toUseCase(final OrderflowEvent<OrderCompletedPayload> event) {

        if (event.payload().orderId() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.orderId");
        }

        return new ApplyOrderCompletedUseCase(new OrderId(event.payload().orderId()), event.metadata().eventId());
    }
}
