package com.deveyk.orderflow.feed.adapter.in.web.mapper;

import com.deveyk.orderflow.feed.adapter.in.web.response.FeedEventResponse;
import com.deveyk.orderflow.feed.application.feed.model.FeedEntry;
import com.deveyk.orderflow.feed.domain.feed.model.FeedAmount;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEvent;

public final class FeedEntryToResponseMapper {

    private FeedEntryToResponseMapper() {
    }

    public static FeedEventResponse toResponse(final FeedEntry entry) {

        final FeedEvent event = entry.event();
        final FeedAmount amount = event.getAmount().orElse(null);

        return FeedEventResponse.builder()
                .id(entry.entryId().value())
                .eventId(event.getEventId())
                .type(event.getType().name())
                .orderId(event.getOrderId())
                .amount(amount != null ? amount.value().toPlainString() : null)
                .currency(amount != null ? amount.currency().getCurrencyCode() : null)
                .reason(event.getReason().orElse(null))
                .occurredAt(event.getOccurredAt())
                .build();
    }
}
