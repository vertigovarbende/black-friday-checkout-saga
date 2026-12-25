package com.deveyk.orderflow.feed.adapter.out.redis;

import com.deveyk.orderflow.feed.domain.feed.model.FeedAmount;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEvent;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEventType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Currency;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

final class FeedStreamFields {

    static final String EVENT_ID = "eventId";
    static final String TYPE = "type";
    static final String ORDER_ID = "orderId";
    static final String AMOUNT = "amount";
    static final String CURRENCY = "currency";
    static final String REASON = "reason";
    static final String OCCURRED_AT = "occurredAt";

    private FeedStreamFields() {

    }

    static Map<String, String> of(final FeedEvent event) {

        final Map<String, String> fields = new LinkedHashMap<>();
        fields.put(EVENT_ID, event.getEventId().toString());
        fields.put(TYPE, event.getType().name());
        fields.put(ORDER_ID, event.getOrderId().toString());

        event.getAmount().ifPresent(amount -> {
            fields.put(AMOUNT, amount.value().toPlainString());
            fields.put(CURRENCY, amount.currency().getCurrencyCode());
        });

        event.getReason().ifPresent(reason -> fields.put(REASON, reason));
        fields.put(OCCURRED_AT, event.getOccurredAt().toString());

        return fields;
    }

    static FeedEvent toEvent(final Map<String, String> fields) {

        final FeedAmount amount = fields.containsKey(AMOUNT)
                ? new FeedAmount(new BigDecimal(fields.get(AMOUNT)), Currency.getInstance(required(fields, CURRENCY)))
                : null;

        return FeedEvent.of(UUID.fromString(required(fields, EVENT_ID)),
                FeedEventType.valueOf(required(fields, TYPE)),
                UUID.fromString(required(fields, ORDER_ID)),
                amount,
                fields.get(REASON),
                Instant.parse(required(fields, OCCURRED_AT)));
    }

    private static String required(final Map<String, String> fields, final String name) {

        final String value = fields.get(name);

        if (value == null) {
            throw new IllegalArgumentException("missing field " + name);
        }

        return value;
    }
}
