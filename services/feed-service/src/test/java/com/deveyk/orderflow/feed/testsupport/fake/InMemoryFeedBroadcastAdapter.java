package com.deveyk.orderflow.feed.testsupport.fake;

import com.deveyk.orderflow.feed.application.feed.port.FeedBroadcastPort;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEntryId;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEvent;

import java.util.ArrayList;
import java.util.List;

// Yayınlananlar kaydedilir; failNextWith bir sonraki yayını verilen hatayla düşürür.
public class InMemoryFeedBroadcastAdapter implements FeedBroadcastPort {

    private final List<FeedEntryId> published = new ArrayList<>();
    private RuntimeException nextFailure;

    public void failNextWith(final RuntimeException failure) {
        this.nextFailure = failure;
    }

    @Override
    public void publish(final FeedEntryId entryId, final FeedEvent event) {
        if (nextFailure != null) {
            final RuntimeException failure = nextFailure;
            nextFailure = null;
            throw failure;
        }
        published.add(entryId);
    }

    public List<FeedEntryId> published() {
        return List.copyOf(published);
    }
}
