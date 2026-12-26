package com.deveyk.orderflow.feed.adapter.in.web.sse;

import com.deveyk.orderflow.feed.application.feed.model.FeedEntry;

import java.io.IOException;

interface FeedSseSink {

    void send(FeedEntry entry) throws IOException;

    void comment(String text) throws IOException;

    void close();
}
