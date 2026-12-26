package com.deveyk.orderflow.feed.adapter.out.redis.pubsub;

import com.deveyk.orderflow.feed.adapter.out.redis.stream.FeedEventToStreamFieldsMapper;
import com.deveyk.orderflow.feed.application.feed.model.FeedEntry;

import java.util.LinkedHashMap;
import java.util.Map;

// Kanaldaki mesaj: "id" (stream id; SSE'de olay id'si) + akıştaki düz alanlar. JSON'a adapter çevirir.
final class FeedEntryToLiveMessageMapper {

    static final String ID = "id";

    private FeedEntryToLiveMessageMapper() {
    }

    static Map<String, String> toMessage(final FeedEntry entry) {

        final Map<String, String> message = new LinkedHashMap<>();

        message.put(ID, entry.entryId().value());
        message.putAll(FeedEventToStreamFieldsMapper.toFields(entry.event()));

        return message;
    }
}
