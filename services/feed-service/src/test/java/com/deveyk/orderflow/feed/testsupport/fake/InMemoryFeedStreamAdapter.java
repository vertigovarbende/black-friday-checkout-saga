package com.deveyk.orderflow.feed.testsupport.fake;

import com.deveyk.orderflow.feed.application.feed.port.FeedStreamPort;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEntryId;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEvent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// Bellekteki akış: id'ler sırayla (1-0, 2-0 …), tekrar eventId'ye göre ayıklanır (XADD IDMP'nin karşılığı).
public class InMemoryFeedStreamAdapter implements FeedStreamPort {

    private final Map<UUID, FeedEntryId> idsByEventId = new LinkedHashMap<>();
    private final List<FeedEvent> entries = new ArrayList<>();

    @Override
    public FeedEntryId append(final FeedEvent event) {

        final FeedEntryId existing = idsByEventId.get(event.getEventId());
        if (existing != null) {
            return existing;
        }

        entries.add(event);
        final FeedEntryId entryId = new FeedEntryId(entries.size() + "-0");
        idsByEventId.put(event.getEventId(), entryId);
        return entryId;
    }

    public List<FeedEvent> entries() {
        return List.copyOf(entries);
    }
}
