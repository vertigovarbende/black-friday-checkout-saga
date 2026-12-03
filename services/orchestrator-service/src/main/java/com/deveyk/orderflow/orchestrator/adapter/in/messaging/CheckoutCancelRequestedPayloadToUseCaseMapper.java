package com.deveyk.orderflow.orchestrator.adapter.in.messaging;

import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyCheckoutCancelRequestedUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.checkout.CheckoutCancelRequestedPayload;
import com.deveyk.orderflow.shared.messaging.exception.InvalidEventException;
import com.deveyk.orderflow.shared.messaging.exception.MessagingErrorCode;

// Saga sadece siparişi ve mesajın kimliğini kullanır; müşteri ve istek zamanı okunmaz (müşteri saga'da var).
final class CheckoutCancelRequestedPayloadToUseCaseMapper {

    private CheckoutCancelRequestedPayloadToUseCaseMapper() {
    }

    static ApplyCheckoutCancelRequestedUseCase toUseCase(final OrderflowEvent<CheckoutCancelRequestedPayload> event) {

        if (event.payload().orderId() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.orderId");
        }

        return new ApplyCheckoutCancelRequestedUseCase(new OrderId(event.payload().orderId()), event.metadata().eventId());
    }
}
