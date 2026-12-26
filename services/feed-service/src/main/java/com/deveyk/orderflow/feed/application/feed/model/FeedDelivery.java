package com.deveyk.orderflow.feed.application.feed.model;

public record FeedDelivery(FeedEntry entry, long previousDeliveries) {
}
