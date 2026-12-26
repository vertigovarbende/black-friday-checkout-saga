package com.deveyk.orderflow.feed.config.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

@ConfigurationProperties("orderflow.feed.stream")
public record FeedStreamProperties(@DefaultValue("orderflow:feed:events") String key,
                                   @DefaultValue("feed") String group,
                                   @DefaultValue("10000") long maxLength,
                                   @DefaultValue("15m") Duration idempotencyWindow,
                                   @DefaultValue("10000") long idempotencyMaxSize,
                                   @DefaultValue("orderflow:feed:events:dead") String deadKey,
                                   @DefaultValue("1000") long deadMaxLength) {

    public FeedStreamProperties {

        if (maxLength < 1) {
            throw new IllegalArgumentException("orderflow.feed.stream.max-length must be at least 1, was " + maxLength);
        }

        if (idempotencyWindow.toSeconds() < 1 || idempotencyWindow.toSeconds() > 86_400) {
            throw new IllegalArgumentException("orderflow.feed.stream.idempotency-window must be 1s – 24h, was " + idempotencyWindow);
        }

        if (idempotencyMaxSize < 1 || idempotencyMaxSize > 10_000) {
            throw new IllegalArgumentException("orderflow.feed.stream.idempotency-max-size must be 1 – 10000, was " + idempotencyMaxSize);
        }

        if (deadMaxLength < 1) {
            throw new IllegalArgumentException("orderflow.feed.stream.dead-max-length must be at least 1, was " + deadMaxLength);
        }

    }
}
