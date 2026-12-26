package com.deveyk.orderflow.feed.adapter.in.web.facade;

import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

public interface FeedFacade {

    SseEmitter stream(String lastEventId);
}
