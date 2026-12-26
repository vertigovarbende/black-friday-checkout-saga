package com.deveyk.orderflow.feed.adapter.in.messaging;

import com.deveyk.orderflow.feed.application.feed.usecase.RecordFeedEventUseCase;
import com.deveyk.orderflow.feed.domain.feed.model.FeedAmount;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEvent;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCompletedPayload;
import com.deveyk.orderflow.shared.messaging.exception.InvalidEventException;
import com.deveyk.orderflow.shared.messaging.exception.MessagingErrorCode;

final class OrderCompletedPayloadToUseCaseMapper {

    private OrderCompletedPayloadToUseCaseMapper() {
    }

    static RecordFeedEventUseCase toUseCase(final OrderflowEvent<OrderCompletedPayload> event) {

        final OrderCompletedPayload payload = event.payload();

        if (payload.orderId() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.orderId");
        }

        if (payload.completedAt() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.completedAt");
        }

        final FeedAmount amount = MoneyAmountToFeedAmountMapper.toFeedAmount(payload.totalAmount(), "payload.totalAmount");
        final FeedEvent feedEvent = FeedEvent.orderCompleted(event.metadata().eventId(), payload.orderId(), amount, payload.completedAt());

        return new RecordFeedEventUseCase(feedEvent);
    }
}
