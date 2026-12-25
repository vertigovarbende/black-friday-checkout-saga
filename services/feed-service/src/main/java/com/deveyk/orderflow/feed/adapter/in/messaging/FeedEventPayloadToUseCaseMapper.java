package com.deveyk.orderflow.feed.adapter.in.messaging;

import com.deveyk.orderflow.feed.application.feed.usecase.RecordFeedEventUseCase;
import com.deveyk.orderflow.feed.domain.feed.model.FeedAmount;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEvent;
import com.deveyk.orderflow.shared.messaging.contract.EventMetadata;
import com.deveyk.orderflow.shared.messaging.contract.MoneyAmount;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCancelledPayload;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCompletedPayload;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCreatedPayload;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentCapturedPayload;
import com.deveyk.orderflow.shared.messaging.exception.InvalidEventException;
import com.deveyk.orderflow.shared.messaging.exception.MessagingErrorCode;

import java.math.BigDecimal;
import java.util.Currency;

// Panel için sadece sipariş, tutar / sebep ve olayın zamanı okunur; müşteri ve satırlar alınmaz. Olayın kimliği
// zarfın eventId'si (EventJsonReader dolu olduğunu garanti eder).
final class FeedEventPayloadToUseCaseMapper {

    private FeedEventPayloadToUseCaseMapper() {
    }

    static RecordFeedEventUseCase orderCreated(final EventMetadata metadata, final OrderCreatedPayload payload) {

        require(payload.orderId(), "payload.orderId");
        require(payload.placedAt(), "payload.placedAt");

        return new RecordFeedEventUseCase(FeedEvent.orderCreated(metadata.eventId(), payload.orderId(),
                amount(payload.totalAmount(), "payload.totalAmount"), payload.placedAt()));
    }

    static RecordFeedEventUseCase paymentCaptured(final EventMetadata metadata, final PaymentCapturedPayload payload) {

        require(payload.orderId(), "payload.orderId");
        require(payload.capturedAt(), "payload.capturedAt");

        return new RecordFeedEventUseCase(FeedEvent.paymentCaptured(metadata.eventId(), payload.orderId(),
                amount(payload.amount(), "payload.amount"), payload.capturedAt()));
    }

    static RecordFeedEventUseCase orderCompleted(final EventMetadata metadata, final OrderCompletedPayload payload) {

        require(payload.orderId(), "payload.orderId");
        require(payload.completedAt(), "payload.completedAt");

        return new RecordFeedEventUseCase(FeedEvent.orderCompleted(metadata.eventId(), payload.orderId(),
                amount(payload.totalAmount(), "payload.totalAmount"), payload.completedAt()));
    }

    static RecordFeedEventUseCase orderCancelled(final EventMetadata metadata, final OrderCancelledPayload payload) {

        require(payload.orderId(), "payload.orderId");
        require(payload.reason(), "payload.reason");
        require(payload.cancelledAt(), "payload.cancelledAt");

        return new RecordFeedEventUseCase(FeedEvent.orderCancelled(metadata.eventId(), payload.orderId(), payload.reason(),
                payload.cancelledAt()));
    }

    private static void require(final Object value, final String field) {
        if (value == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, field);
        }
    }

    private static FeedAmount amount(final MoneyAmount money, final String field) {

        require(money, field);
        require(money.amount(), field + ".amount");
        require(money.currency(), field + ".currency");

        final BigDecimal value;
        try {
            value = new BigDecimal(money.amount());
        } catch (final NumberFormatException e) {
            throw new InvalidEventException(MessagingErrorCode.INVALID_EVENT_FIELD, e, field + ".amount", money.amount());
        }

        final Currency currency;
        try {
            currency = Currency.getInstance(money.currency());
        } catch (final IllegalArgumentException e) {
            throw new InvalidEventException(MessagingErrorCode.INVALID_EVENT_FIELD, e, field + ".currency", money.currency());
        }

        return new FeedAmount(value, currency);
    }
}
