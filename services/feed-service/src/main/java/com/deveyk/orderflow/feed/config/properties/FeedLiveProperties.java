package com.deveyk.orderflow.feed.config.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

@ConfigurationProperties("orderflow.feed.live")
public record FeedLiveProperties(@DefaultValue("orderflow:feed:live") String channel,
                                 @DefaultValue("5s") Duration retryInterval) {

    public FeedLiveProperties {

        if (retryInterval.isNegative() || retryInterval.isZero()) {
            throw new IllegalArgumentException("orderflow.feed.live.retry-interval must be positive, was " + retryInterval);
        }

    }
}
