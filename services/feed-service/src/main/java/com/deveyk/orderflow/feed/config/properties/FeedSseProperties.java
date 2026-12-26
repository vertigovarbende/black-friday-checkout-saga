package com.deveyk.orderflow.feed.config.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

// orderflow.feed.sse.* : tarayıcı başına kuyruk, heartbeat, geri verme sınırı (09 §8).
@ConfigurationProperties("orderflow.feed.sse")
public record FeedSseProperties(@DefaultValue("256") int queueCapacity,
                                @DefaultValue("64") int maxConsecutiveDrops,
                                @DefaultValue("15s") Duration heartbeat,
                                @DefaultValue("30m") Duration timeout,
                                @DefaultValue("1000") int replayLimit,
                                @DefaultValue("20") int initialLimit) {

    public FeedSseProperties {

        if (queueCapacity < 1) {
            throw new IllegalArgumentException("orderflow.feed.sse.queue-capacity must be at least 1, was " + queueCapacity);
        }

        if (maxConsecutiveDrops < 1) {
            throw new IllegalArgumentException("orderflow.feed.sse.max-consecutive-drops must be at least 1, was " + maxConsecutiveDrops);
        }

        if (heartbeat.isNegative() || heartbeat.isZero()) {
            throw new IllegalArgumentException("orderflow.feed.sse.heartbeat must be positive, was " + heartbeat);
        }

        if (timeout.isNegative() || timeout.isZero()) {
            throw new IllegalArgumentException("orderflow.feed.sse.timeout must be positive, was " + timeout);
        }

        if (replayLimit < 1) {
            throw new IllegalArgumentException("orderflow.feed.sse.replay-limit must be at least 1, was " + replayLimit);
        }

        if (initialLimit < 0) {
            throw new IllegalArgumentException("orderflow.feed.sse.initial-limit must be zero or positive, was " + initialLimit);
        }

    }
}
