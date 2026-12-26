package com.deveyk.orderflow.feed.adapter.in.web.sse;

import com.deveyk.orderflow.feed.adapter.in.web.mapper.FeedEntryToResponseMapper;
import com.deveyk.orderflow.feed.application.feed.model.FeedEntry;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;

final class SseEmitterSink implements FeedSseSink {

    private final SseEmitter emitter;

    SseEmitterSink(final SseEmitter emitter) {
        this.emitter = emitter;
    }

    @Override
    public void send(final FeedEntry entry) throws IOException {
        emitter.send(SseEmitter.event()
                .id(entry.entryId().value())
                .data(FeedEntryToResponseMapper.toResponse(entry), MediaType.APPLICATION_JSON));
    }

    @Override
    public void comment(final String text) throws IOException {
        emitter.send(SseEmitter.event()
                .comment(text));
    }

    @Override
    public void close() {
        try {
            emitter.complete();
        } catch (final IllegalStateException e) {
            // Zaten tamamlanmış.
        }
    }
}
