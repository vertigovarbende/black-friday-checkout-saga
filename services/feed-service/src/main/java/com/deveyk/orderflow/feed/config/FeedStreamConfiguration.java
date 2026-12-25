package com.deveyk.orderflow.feed.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({FeedStreamProperties.class, FeedConsumerProperties.class, FeedLiveProperties.class})
public class FeedStreamConfiguration {
}
