package com.deveyk.orderflow.feed.adapter.out.redis.stream;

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
}
