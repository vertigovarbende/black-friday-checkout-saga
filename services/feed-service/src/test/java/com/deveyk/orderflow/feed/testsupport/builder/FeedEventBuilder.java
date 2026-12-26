package com.deveyk.orderflow.feed.testsupport.builder;

import com.deveyk.orderflow.feed.domain.feed.model.FeedAmount;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEvent;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEventType;
import com.deveyk.orderflow.feed.testsupport.FeedValidTestData;
import com.deveyk.orderflow.shared.testsupport.TestDataBuilder;

import java.time.Instant;
import java.util.UUID;

// Varsayılanı yeni bir eventId'li ORDER_CREATED. withType tutarı ve sebebi tipe göre doldurur.
public class FeedEventBuilder implements TestDataBuilder<FeedEvent> {

    private UUID eventId;
    private FeedEventType type;
    private UUID orderId;
    private FeedAmount amount;
    private String reason;
    private Instant occurredAt;

    public FeedEventBuilder withValidValues() {
        this.eventId = UUID.randomUUID();
        this.orderId = FeedValidTestData.Order.ID;
        this.occurredAt = FeedValidTestData.NOW;
        return withType(FeedEventType.ORDER_CREATED);
    }

    public FeedEventBuilder withEventId(final UUID eventId) {
        this.eventId = eventId;
        return this;
    }

    public FeedEventBuilder withType(final FeedEventType type) {
        this.type = type;
        this.amount = type.hasAmount() ? FeedValidTestData.AMOUNT : null;
        this.reason = type.hasReason() ? FeedValidTestData.CANCELLATION_REASON : null;
        return this;
    }

    public FeedEventBuilder withOrderId(final UUID orderId) {
        this.orderId = orderId;
        return this;
    }

    @Override
    public FeedEvent build() {
        return FeedEvent.of(eventId, type, orderId, amount, reason, occurredAt);
    }
}
