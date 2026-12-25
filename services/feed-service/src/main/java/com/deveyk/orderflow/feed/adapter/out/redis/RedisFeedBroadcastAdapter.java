package com.deveyk.orderflow.feed.adapter.out.redis;

import com.deveyk.orderflow.feed.application.feed.port.FeedBroadcastPort;
import com.deveyk.orderflow.feed.config.FeedLiveProperties;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEntryId;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEvent;
import com.deveyk.orderflow.shared.redis.RedisGuard;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

// Kanala JSON: akıştaki düz alanlar + "id" (stream id; SSE'de olay id'si, 7c-3).
@Component
@RequiredArgsConstructor
class RedisFeedBroadcastAdapter implements FeedBroadcastPort {

    static final String USE = "feed-broadcast";
    static final String ID = "id";
    static final String BROADCAST_COUNTER = "orderflow.feed.events.broadcast";

    private final StringRedisTemplate redis;
    private final RedisGuard redisGuard;
    private final FeedLiveProperties properties;
    private final JsonMapper jsonMapper;
    private final MeterRegistry meterRegistry;

    @Override
    public void publish(final FeedEntryId entryId, final FeedEvent event) {

        final Map<String, String> message = new LinkedHashMap<>();
        message.put(ID, entryId.value());
        message.putAll(FeedStreamFields.of(event));
        final String json = jsonMapper.writeValueAsString(message);

        redisGuard.callOrThrow(USE, () -> redis.convertAndSend(properties.channel(), json));
        meterRegistry.counter(BROADCAST_COUNTER, "type", event.getType().name().toLowerCase(Locale.ROOT)).increment();
    }
}
