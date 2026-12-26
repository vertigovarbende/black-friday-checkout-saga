package com.deveyk.orderflow.feed.application.feed.port;

import com.deveyk.orderflow.feed.application.feed.model.FeedDelivery;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEntryId;

import java.util.List;

public interface FeedStreamConsumerPort {

    List<FeedDelivery> poll();

    void acknowledge(FeedEntryId entryId);

    void deadLetter(FeedDelivery delivery);
}
