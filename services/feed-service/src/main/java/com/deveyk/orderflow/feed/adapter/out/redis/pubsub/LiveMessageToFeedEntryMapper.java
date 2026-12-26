package com.deveyk.orderflow.feed.adapter.out.redis.pubsub;

import com.deveyk.orderflow.feed.adapter.out.redis.stream.StreamFieldsToFeedEventMapper;
import com.deveyk.orderflow.feed.application.feed.model.FeedEntry;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEntryId;

import java.util.HashMap;
import java.util.Map;

// FeedEntryToLiveMessageMapper'ın tersi. Okunamayan mesaj RuntimeException.
final class LiveMessageToFeedEntryMapper {

    private LiveMessageToFeedEntryMapper() {
    }

    static FeedEntry toEntry(final Map<String, String> message) {

        final Map<String, String> fields = new HashMap<>(message);
        final FeedEntryId entryId = new FeedEntryId(fields.remove(FeedEntryToLiveMessageMapper.ID));

        return new FeedEntry(entryId, StreamFieldsToFeedEventMapper.toEvent(fields));
    }
}
