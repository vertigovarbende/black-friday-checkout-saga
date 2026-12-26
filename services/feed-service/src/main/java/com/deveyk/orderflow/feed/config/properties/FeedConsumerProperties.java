package com.deveyk.orderflow.feed.config.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

@ConfigurationProperties("orderflow.feed.consumer")
public record FeedConsumerProperties(@DefaultValue("true") boolean enabled,
                                     @DefaultValue("feed-local") String name,
                                     @DefaultValue("100") int batchSize,
                                     @DefaultValue("2s") Duration block,
                                     @DefaultValue("30s") Duration claimIdle,
                                     @DefaultValue("3") int maxDeliveries,
                                     @DefaultValue("1s") Duration retryBackoff,
                                     @DefaultValue("30s") Duration maxRetryBackoff) {

    public FeedConsumerProperties {

        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("orderflow.feed.consumer.name must not be blank");
        }

        if (batchSize < 1) {
            throw new IllegalArgumentException("orderflow.feed.consumer.batch-size must be at least 1, was " + batchSize);
        }

        if (block.toMillis() < 1 || claimIdle.toMillis() < 1) {
            throw new IllegalArgumentException("orderflow.feed.consumer.block and claim-idle must be at least 1 ms");
        }

        if (maxDeliveries < 1) {
            throw new IllegalArgumentException("orderflow.feed.consumer.max-deliveries must be at least 1, was " + maxDeliveries);
        }

        if (retryBackoff.toMillis() < 1 || maxRetryBackoff.compareTo(retryBackoff) < 0) {
            throw new IllegalArgumentException("orderflow.feed.consumer.retry-backoff must be at least 1 ms and not above max-retry-backoff");
        }

    }
}
