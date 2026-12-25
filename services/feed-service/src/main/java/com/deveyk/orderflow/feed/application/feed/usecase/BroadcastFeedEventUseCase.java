package com.deveyk.orderflow.feed.application.feed.usecase;

import com.deveyk.orderflow.feed.domain.feed.exception.FeedErrorCode;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEntryId;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEvent;
import com.deveyk.orderflow.shared.application.UseCase;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;

public record BroadcastFeedEventUseCase(FeedEntryId entryId, FeedEvent event) implements UseCase {

    public BroadcastFeedEventUseCase {

        if (entryId == null) {
            throw new DomainValidationException(FeedErrorCode.ENTRY_ID_REQUIRED);
        }

        if (event == null) {
            throw new DomainValidationException(FeedErrorCode.EVENT_REQUIRED);
        }

    }
}
