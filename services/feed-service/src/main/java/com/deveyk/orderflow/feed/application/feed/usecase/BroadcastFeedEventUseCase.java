package com.deveyk.orderflow.feed.application.feed.usecase;

import com.deveyk.orderflow.feed.application.feed.model.FeedEntry;
import com.deveyk.orderflow.feed.domain.feed.exception.FeedErrorCode;
import com.deveyk.orderflow.shared.application.UseCase;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;

public record BroadcastFeedEventUseCase(FeedEntry entry) implements UseCase {

    public BroadcastFeedEventUseCase {
        if (entry == null) {
            throw new DomainValidationException(FeedErrorCode.EVENT_REQUIRED);
        }
    }
}
