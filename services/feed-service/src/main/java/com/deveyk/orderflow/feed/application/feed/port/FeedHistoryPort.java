package com.deveyk.orderflow.feed.application.feed.port;

import com.deveyk.orderflow.feed.application.feed.model.FeedEntry;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEntryId;

import java.util.List;

// İkisi de eskiden yeniye döner.
public interface FeedHistoryPort {

    List<FeedEntry> latest(int limit);

    List<FeedEntry> latestAfter(FeedEntryId lastSeen, int limit);
}
