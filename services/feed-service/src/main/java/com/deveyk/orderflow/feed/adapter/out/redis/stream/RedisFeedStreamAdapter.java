package com.deveyk.orderflow.feed.adapter.out.redis.stream;

import com.deveyk.orderflow.feed.adapter.out.redis.support.FeedMetricTags;
import com.deveyk.orderflow.feed.adapter.out.redis.support.FeedRedisCommands;
import com.deveyk.orderflow.feed.application.feed.port.FeedStreamPort;
import com.deveyk.orderflow.feed.config.properties.FeedStreamProperties;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEntryId;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEvent;
import com.deveyk.orderflow.shared.redis.RedisGuard;
import io.lettuce.core.XAddArgs;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
class RedisFeedStreamAdapter implements FeedStreamPort {

    static final String USE = "feed-stream";
    static final String PRODUCER = "feed-service";
    static final String RECORDED_COUNTER = "orderflow.feed.events.recorded";

    private final FeedRedisCommands redis;
    private final RedisGuard redisGuard;
    private final FeedStreamProperties properties;
    private final MeterRegistry meterRegistry;

    @Override
    public FeedEntryId append(final FeedEvent event) {

        final XAddArgs args = new XAddArgs()
                .idmp(PRODUCER, event.getEventId().toString())
                .maxlen(properties.maxLength())
                .approximateTrimming();

        final Map<String, String> fields = FeedEventToStreamFieldsMapper.toFields(event);
        final String entryId = redisGuard.callOrThrow(USE, () -> redis.sync().xadd(properties.key(), args, fields));

        meterRegistry.counter(RECORDED_COUNTER, FeedMetricTags.TYPE, FeedMetricTags.type(event.getType())).increment();
        return new FeedEntryId(entryId);
    }
}
