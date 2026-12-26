package com.deveyk.orderflow.feed.adapter.in.messaging;

import com.deveyk.orderflow.feed.application.feed.usecase.RecordFeedEventUseCase;
import com.deveyk.orderflow.feed.domain.feed.model.FeedAmount;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEvent;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCreatedPayload;
import com.deveyk.orderflow.shared.messaging.exception.InvalidEventException;
import com.deveyk.orderflow.shared.messaging.exception.MessagingErrorCode;

// Panel olayının kimliği zarfın eventId'si: tekrarı XADD IDMP ayıklar (deney 12.7).
final class OrderCreatedPayloadToUseCaseMapper {

    private OrderCreatedPayloadToUseCaseMapper() {
    }

    static RecordFeedEventUseCase toUseCase(final OrderflowEvent<OrderCreatedPayload> event) {

        final OrderCreatedPayload payload = event.payload();

        if (payload.orderId() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.orderId");
        }

        if (payload.placedAt() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.placedAt");
        }

        final FeedAmount amount = MoneyAmountToFeedAmountMapper.toFeedAmount(payload.totalAmount(), "payload.totalAmount");
        final FeedEvent feedEvent = FeedEvent.orderCreated(event.metadata().eventId(), payload.orderId(), amount, payload.placedAt());

        return new RecordFeedEventUseCase(feedEvent);
    }
}
