package com.deveyk.orderflow.feed.adapter.out.redis;

import com.deveyk.orderflow.feed.domain.feed.model.FeedEvent;

import java.util.LinkedHashMap;
import java.util.Map;

// Akıştaki kaydın alanları: düz, redis-cli ile okunur (XRANGE orderflow:feed:events - +). Tutar ve sebep sadece olayın
// tipinde varsa yazılır.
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
}
