package com.deveyk.orderflow.feed.adapter.out.redis.pubsub;

import com.deveyk.orderflow.feed.adapter.out.redis.support.FeedMetricTags;
import com.deveyk.orderflow.feed.application.feed.model.FeedEntry;
import com.deveyk.orderflow.feed.application.feed.port.FeedBroadcastPort;
import com.deveyk.orderflow.feed.config.properties.FeedLiveProperties;
import com.deveyk.orderflow.shared.redis.RedisGuard;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
@RequiredArgsConstructor
class RedisFeedBroadcastAdapter implements FeedBroadcastPort {

    static final String USE = "feed-broadcast";
    static final String BROADCAST_COUNTER = "orderflow.feed.events.broadcast";

    private final StringRedisTemplate redis;
    private final RedisGuard redisGuard;
    private final FeedLiveProperties properties;
    private final JsonMapper jsonMapper;
    private final MeterRegistry meterRegistry;

    @Override
    public void publish(final FeedEntry entry) {

        final String json = jsonMapper.writeValueAsString(FeedEntryToLiveMessageMapper.toMessage(entry));

        redisGuard.callOrThrow(USE, () -> redis.convertAndSend(properties.channel(), json));
        meterRegistry.counter(BROADCAST_COUNTER, FeedMetricTags.TYPE, FeedMetricTags.type(entry.event().getType())).increment();
    }
}
