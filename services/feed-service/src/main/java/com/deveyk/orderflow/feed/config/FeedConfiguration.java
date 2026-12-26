package com.deveyk.orderflow.feed.config;

import com.deveyk.orderflow.feed.config.properties.FeedConsumerProperties;
import com.deveyk.orderflow.feed.config.properties.FeedLiveProperties;
import com.deveyk.orderflow.feed.config.properties.FeedSseProperties;
import com.deveyk.orderflow.feed.config.properties.FeedStreamProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({FeedStreamProperties.class, FeedConsumerProperties.class, FeedLiveProperties.class, FeedSseProperties.class})
public class FeedConfiguration {
}
