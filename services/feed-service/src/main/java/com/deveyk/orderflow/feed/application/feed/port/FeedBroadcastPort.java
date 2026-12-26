package com.deveyk.orderflow.feed.application.feed.port;

import com.deveyk.orderflow.feed.application.feed.model.FeedEntry;

public interface FeedBroadcastPort {

    void publish(FeedEntry entry);
}
