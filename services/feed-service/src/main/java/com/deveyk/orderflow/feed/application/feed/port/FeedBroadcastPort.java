package com.deveyk.orderflow.feed.application.feed.port;

import com.deveyk.orderflow.feed.domain.feed.model.FeedEntryId;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEvent;

public interface FeedBroadcastPort {

    void publish(FeedEntryId entryId, FeedEvent event);
}
