package com.deveyk.orderflow.feed.adapter.in.web.controller;

import com.deveyk.orderflow.feed.adapter.in.web.facade.FeedFacade;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Slf4j
@RestController
@RequestMapping("/api/v1/feed")
@RequiredArgsConstructor
class FeedController {

    static final String LAST_EVENT_ID = "Last-Event-ID";

    private final FeedFacade feedFacade;

    @GetMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    SseEmitter stream(@RequestHeader(name = LAST_EVENT_ID, required = false) final String lastEventId) {
        return feedFacade.stream(lastEventId);
    }

    // İstemci gidince fırlar; cevap yazılamaz, global handler'a gitmesin.
    @ExceptionHandler(AsyncRequestNotUsableException.class)
    void clientGone(final AsyncRequestNotUsableException exception) {
        log.debug("Feed SSE client gone", exception);
    }
}
