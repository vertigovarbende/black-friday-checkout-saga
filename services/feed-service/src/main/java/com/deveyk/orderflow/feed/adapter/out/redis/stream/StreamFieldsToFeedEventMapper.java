package com.deveyk.orderflow.feed.adapter.out.redis.stream;

import com.deveyk.orderflow.feed.domain.feed.model.FeedAmount;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEvent;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEventType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Currency;
import java.util.Map;
import java.util.UUID;

public final class StreamFieldsToFeedEventMapper {

    private StreamFieldsToFeedEventMapper() {
    }

    public static FeedEvent toEvent(final Map<String, String> fields) {

        final UUID eventId = UUID.fromString(required(fields, FeedStreamFields.EVENT_ID));
        final FeedEventType type = FeedEventType.valueOf(required(fields, FeedStreamFields.TYPE));
        final UUID orderId = UUID.fromString(required(fields, FeedStreamFields.ORDER_ID));
        final Instant occurredAt = Instant.parse(required(fields, FeedStreamFields.OCCURRED_AT));

        return FeedEvent.of(eventId, type, orderId, toAmount(fields), fields.get(FeedStreamFields.REASON), occurredAt);
    }

    private static FeedAmount toAmount(final Map<String, String> fields) {

        if (!fields.containsKey(FeedStreamFields.AMOUNT)) {
            return null;
        }

        final BigDecimal value = new BigDecimal(fields.get(FeedStreamFields.AMOUNT));
        final Currency currency = Currency.getInstance(required(fields, FeedStreamFields.CURRENCY));

        return new FeedAmount(value, currency);
    }

    private static String required(final Map<String, String> fields, final String name) {

        final String value = fields.get(name);

        if (value == null) {
            throw new IllegalArgumentException("missing field " + name);
        }

        return value;
    }
}
