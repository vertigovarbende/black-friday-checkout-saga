package com.deveyk.orderflow.feed.application.feed.port;

import com.deveyk.orderflow.feed.application.feed.model.FeedEntry;

import java.util.function.Consumer;

public interface FeedLivePort {

    void subscribe(Consumer<FeedEntry> listener);
}
