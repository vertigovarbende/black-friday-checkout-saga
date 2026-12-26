package com.deveyk.orderflow.feed.adapter.out.redis.support;

import com.deveyk.orderflow.feed.domain.feed.model.FeedEventType;

import java.util.Locale;

public final class FeedMetricTags {

    public static final String TYPE = "type";

    private FeedMetricTags() {
    }

    // ORDER_CREATED → order_created
    public static String type(final FeedEventType type) {
        return type.name().toLowerCase(Locale.ROOT);
    }
}
