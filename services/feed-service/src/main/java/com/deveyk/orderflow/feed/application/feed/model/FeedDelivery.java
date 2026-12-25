package com.deveyk.orderflow.feed.application.feed.model;

import com.deveyk.orderflow.feed.domain.feed.model.FeedEntryId;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEvent;

public record FeedDelivery(FeedEntryId entryId, FeedEvent event, long previousDeliveries) {
}
