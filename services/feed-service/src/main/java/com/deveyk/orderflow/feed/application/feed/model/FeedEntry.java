package com.deveyk.orderflow.feed.application.feed.model;

import com.deveyk.orderflow.feed.domain.feed.exception.FeedErrorCode;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEntryId;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEvent;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;

public record FeedEntry(FeedEntryId entryId, FeedEvent event) {

    public FeedEntry {

        if (entryId == null) {
            throw new DomainValidationException(FeedErrorCode.ENTRY_ID_REQUIRED);
        }

        if (event == null) {
            throw new DomainValidationException(FeedErrorCode.EVENT_REQUIRED);
        }

    }
}
