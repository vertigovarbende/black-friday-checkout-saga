package com.deveyk.orderflow.feed.adapter.in.messaging;

import com.deveyk.orderflow.feed.application.feed.usecase.RecordFeedEventUseCase;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEvent;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCancelledPayload;
import com.deveyk.orderflow.shared.messaging.exception.InvalidEventException;
import com.deveyk.orderflow.shared.messaging.exception.MessagingErrorCode;

// Sebep panelde metin olarak gösterilir: bilinmeyen sebep de geçer (notification-service'in aksine).
final class OrderCancelledPayloadToUseCaseMapper {

    private OrderCancelledPayloadToUseCaseMapper() {
    }

    static RecordFeedEventUseCase toUseCase(final OrderflowEvent<OrderCancelledPayload> event) {

        final OrderCancelledPayload payload = event.payload();

        if (payload.orderId() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.orderId");
        }

        if (payload.reason() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.reason");
        }

        if (payload.cancelledAt() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.cancelledAt");
        }

        final FeedEvent feedEvent = FeedEvent.orderCancelled(event.metadata().eventId(), payload.orderId(), payload.reason(), payload.cancelledAt());

        return new RecordFeedEventUseCase(feedEvent);
    }
}
