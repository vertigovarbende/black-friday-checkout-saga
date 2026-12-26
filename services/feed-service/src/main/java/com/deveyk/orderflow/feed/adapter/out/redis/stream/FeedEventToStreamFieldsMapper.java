package com.deveyk.orderflow.feed.adapter.out.redis.stream;

import com.deveyk.orderflow.feed.domain.feed.model.FeedEvent;

import java.util.LinkedHashMap;
import java.util.Map;

// Akışta düz alanlar: redis-cli'da okunur, tutar ve sebep tipe göre (09 §8).
public final class FeedEventToStreamFieldsMapper {

    private FeedEventToStreamFieldsMapper() {
    }

    public static Map<String, String> toFields(final FeedEvent event) {

        final Map<String, String> fields = new LinkedHashMap<>();

        fields.put(FeedStreamFields.EVENT_ID, event.getEventId().toString());
        fields.put(FeedStreamFields.TYPE, event.getType().name());
        fields.put(FeedStreamFields.ORDER_ID, event.getOrderId().toString());

        event.getAmount().ifPresent(amount -> {
            fields.put(FeedStreamFields.AMOUNT, amount.value().toPlainString());
            fields.put(FeedStreamFields.CURRENCY, amount.currency().getCurrencyCode());
        });

        event.getReason().ifPresent(reason -> fields.put(FeedStreamFields.REASON, reason));
        fields.put(FeedStreamFields.OCCURRED_AT, event.getOccurredAt().toString());

        return fields;
    }
}
