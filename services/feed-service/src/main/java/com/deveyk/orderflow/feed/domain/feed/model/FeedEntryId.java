package com.deveyk.orderflow.feed.domain.feed.model;

import com.deveyk.orderflow.feed.domain.feed.exception.FeedErrorCode;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;

// Olayın akıştaki yeri: Redis Stream id'si (<ms>-<sıra>). SSE'de olay id'si olarak tarayıcıya gider (09 §8).
public record FeedEntryId(String value) {

    public FeedEntryId {
        if (value == null || value.isBlank()) {
            throw new DomainValidationException(FeedErrorCode.ENTRY_ID_REQUIRED);
        }
    }
}
