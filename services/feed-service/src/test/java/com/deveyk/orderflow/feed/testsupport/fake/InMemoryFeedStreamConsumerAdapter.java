package com.deveyk.orderflow.feed.testsupport.fake;

import com.deveyk.orderflow.feed.application.feed.model.FeedDelivery;
import com.deveyk.orderflow.feed.application.feed.port.FeedStreamConsumerPort;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEntryId;

import java.util.ArrayList;
import java.util.List;

// Bir sonraki poll'un döndüreceği teslimler elle verilir; onaylananlar ve dead stream'e gidenler kaydedilir.
public class InMemoryFeedStreamConsumerAdapter implements FeedStreamConsumerPort {

    private final List<FeedDelivery> next = new ArrayList<>();
    private final List<FeedEntryId> acknowledged = new ArrayList<>();
    private final List<FeedDelivery> deadLettered = new ArrayList<>();

    public void deliverOnNextPoll(final FeedDelivery... deliveries) {
        next.addAll(List.of(deliveries));
    }

    @Override
    public List<FeedDelivery> poll() {
        final List<FeedDelivery> deliveries = List.copyOf(next);
        next.clear();
        return deliveries;
    }

    @Override
    public void acknowledge(final FeedEntryId entryId) {
        acknowledged.add(entryId);
    }

    @Override
    public void deadLetter(final FeedDelivery delivery) {
        deadLettered.add(delivery);
    }

    public List<FeedEntryId> acknowledged() {
        return List.copyOf(acknowledged);
    }

    public List<FeedDelivery> deadLettered() {
        return List.copyOf(deadLettered);
    }
}
