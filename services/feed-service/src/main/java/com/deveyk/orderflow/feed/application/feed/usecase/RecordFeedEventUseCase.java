package com.deveyk.orderflow.feed.application.feed.usecase;

import com.deveyk.orderflow.feed.domain.feed.exception.FeedErrorCode;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEvent;
import com.deveyk.orderflow.shared.application.UseCase;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;

// Kafka'dan gelen bir sipariş / ödeme olayını canlı akışa yazmak.
public record RecordFeedEventUseCase(FeedEvent event) implements UseCase {

    public RecordFeedEventUseCase {
        if (event == null) {
            throw new DomainValidationException(FeedErrorCode.EVENT_REQUIRED);
        }
    }
}
