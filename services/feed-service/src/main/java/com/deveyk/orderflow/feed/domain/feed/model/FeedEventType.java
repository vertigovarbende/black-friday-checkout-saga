package com.deveyk.orderflow.feed.domain.feed.model;

public enum FeedEventType {

    ORDER_CREATED(true, false),
    PAYMENT_CAPTURED(true, false),
    ORDER_COMPLETED(true, false),
    ORDER_CANCELLED(false, true);

    private final boolean hasAmount;
    private final boolean hasReason;

    FeedEventType(final boolean hasAmount, final boolean hasReason) {
        this.hasAmount = hasAmount;
        this.hasReason = hasReason;
    }

    public boolean hasAmount() {
        return hasAmount;
    }

    public boolean hasReason() {
        return hasReason;
    }
}
