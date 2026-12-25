package com.deveyk.orderflow.feed.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

// orderflow.feed.live.* : canlı yayının Pub/Sub kanalı (09 §8).
@ConfigurationProperties("orderflow.feed.live")
public record FeedLiveProperties(@DefaultValue("orderflow:feed:live") String channel) {
}
