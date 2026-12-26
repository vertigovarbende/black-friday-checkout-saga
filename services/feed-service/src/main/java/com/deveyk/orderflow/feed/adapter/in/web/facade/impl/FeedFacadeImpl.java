package com.deveyk.orderflow.feed.adapter.in.web.facade.impl;

import com.deveyk.orderflow.feed.adapter.in.web.facade.FeedFacade;
import com.deveyk.orderflow.feed.adapter.in.web.mapper.LastEventIdToEntryIdMapper;
import com.deveyk.orderflow.feed.adapter.in.web.sse.FeedSseConnectionRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Component
@RequiredArgsConstructor
class FeedFacadeImpl implements FeedFacade {

    private final FeedSseConnectionRegistry feedSseConnectionRegistry;

    @Override
    public SseEmitter stream(final String lastEventId) {
        return feedSseConnectionRegistry.connect(LastEventIdToEntryIdMapper.toEntryId(lastEventId));
    }
}
