package com.deveyk.orderflow.feed.testsupport.fake;

import com.deveyk.orderflow.feed.application.feed.port.FeedStreamPort;
import com.deveyk.orderflow.feed.testsupport.contract.FeedStreamPortContract;

class InMemoryFeedStreamAdapterContractTest implements FeedStreamPortContract {

    private final InMemoryFeedStreamAdapter adapter = new InMemoryFeedStreamAdapter();

    @Override
    public FeedStreamPort feedStreamPort() {
        return adapter;
    }
}
