package com.deveyk.orderflow.feed.adapter.in.web.mapper;

import com.deveyk.orderflow.feed.domain.feed.model.FeedEntryId;

// Tarayıcı yeniden bağlanırken Last-Event-ID'yi kendisi gönderir. Yoksa ya da stream id değilse geri verme yok (null).
public final class LastEventIdToEntryIdMapper {

    private LastEventIdToEntryIdMapper() {
    }

    public static FeedEntryId toEntryId(final String lastEventId) {

        if (!FeedEntryId.isValid(lastEventId)) {
            return null;
        }

        return new FeedEntryId(lastEventId);
    }
}
