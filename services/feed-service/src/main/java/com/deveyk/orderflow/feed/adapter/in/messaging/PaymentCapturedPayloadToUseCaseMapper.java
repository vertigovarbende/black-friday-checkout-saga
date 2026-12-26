package com.deveyk.orderflow.feed.adapter.in.messaging;

import com.deveyk.orderflow.feed.application.feed.usecase.RecordFeedEventUseCase;
import com.deveyk.orderflow.feed.domain.feed.model.FeedAmount;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEvent;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentCapturedPayload;
import com.deveyk.orderflow.shared.messaging.exception.InvalidEventException;
import com.deveyk.orderflow.shared.messaging.exception.MessagingErrorCode;

final class PaymentCapturedPayloadToUseCaseMapper {

    private PaymentCapturedPayloadToUseCaseMapper() {
    }

    static RecordFeedEventUseCase toUseCase(final OrderflowEvent<PaymentCapturedPayload> event) {

        final PaymentCapturedPayload payload = event.payload();

        if (payload.orderId() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.orderId");
        }

        if (payload.capturedAt() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.capturedAt");
        }

        final FeedAmount amount = MoneyAmountToFeedAmountMapper.toFeedAmount(payload.amount(), "payload.amount");
        final FeedEvent feedEvent = FeedEvent.paymentCaptured(event.metadata().eventId(), payload.orderId(), amount, payload.capturedAt());

        return new RecordFeedEventUseCase(feedEvent);
    }
}
