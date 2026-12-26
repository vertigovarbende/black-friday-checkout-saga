package com.deveyk.orderflow.feed.adapter.out.redis.stream;

import com.deveyk.orderflow.feed.adapter.out.redis.support.FeedRedisCommands;
import com.deveyk.orderflow.feed.adapter.out.redis.support.RedisErrorReply;
import com.deveyk.orderflow.feed.application.feed.model.FeedDelivery;
import com.deveyk.orderflow.feed.application.feed.model.FeedEntry;
import com.deveyk.orderflow.feed.application.feed.port.FeedStreamConsumerPort;
import com.deveyk.orderflow.feed.config.properties.FeedConsumerProperties;
import com.deveyk.orderflow.feed.config.properties.FeedStreamProperties;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEntryId;
import com.deveyk.orderflow.shared.redis.RedisGuard;
import io.lettuce.core.Consumer;
import io.lettuce.core.RedisCommandExecutionException;
import io.lettuce.core.StreamMessage;
import io.lettuce.core.XReadArgs;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
class RedisFeedStreamConsumerAdapter implements FeedStreamConsumerPort {

    static final String USE = "feed-consumer";
    static final String DEAD_COUNTER = "orderflow.feed.events.dead";
    static final String SOURCE_ID = "sourceId";
    static final String DELIVERIES = "deliveries";
    static final String REASON = "deadReason";

    static final String DEAD_LETTER_SCRIPT = "redis/feed-dead-letter.lua";
    private static final RedisScript<String> DEAD_LETTER = RedisScript.of(new ClassPathResource(DEAD_LETTER_SCRIPT), String.class);

    private final FeedRedisCommands redis;
    private final StringRedisTemplate redisTemplate;
    private final RedisGuard redisGuard;
    private final FeedStreamSetup setup;
    private final FeedStreamProperties streamProperties;
    private final FeedConsumerProperties consumerProperties;
    private final MeterRegistry meterRegistry;
    private final Consumer<String> consumer;

    RedisFeedStreamConsumerAdapter(final FeedRedisCommands redis,
                                   final StringRedisTemplate redisTemplate,
                                   final RedisGuard redisGuard,
                                   final FeedStreamSetup setup,
                                   final FeedStreamProperties streamProperties,
                                   final FeedConsumerProperties consumerProperties,
                                   final MeterRegistry meterRegistry) {
        this.redis = redis;
        this.redisTemplate = redisTemplate;
        this.redisGuard = redisGuard;
        this.setup = setup;
        this.streamProperties = streamProperties;
        this.consumerProperties = consumerProperties;
        this.meterRegistry = meterRegistry;
        this.consumer = Consumer.from(streamProperties.group(), consumerProperties.name());
    }

    @Override
    public List<FeedDelivery> poll() {

        final List<StreamMessage<String, String>> messages = redisGuard.callOrThrow(USE, this::read);
        final List<FeedDelivery> deliveries = new ArrayList<>();

        for (final StreamMessage<String, String> message : messages) {

            final FeedEntryId entryId = new FeedEntryId(message.getId());
            final long previousDeliveries = message.getDeliveredCount() != null ? message.getDeliveredCount() : 0;

            if (message.getBody() == null || message.getBody().isEmpty()) {
                acknowledge(entryId);
                continue;
            }

            try {
                final FeedEntry entry = new FeedEntry(entryId, StreamFieldsToFeedEventMapper.toEvent(message.getBody()));
                deliveries.add(new FeedDelivery(entry, previousDeliveries));
            } catch (final RuntimeException e) {
                log.warn("Unreadable feed entry moved to dead stream entryId={}: {}", entryId.value(), e.getMessage());
                moveToDead(entryId, message.getBody(), previousDeliveries, "unreadable: " + e.getMessage(), "unreadable");
            }
        }

        return deliveries;
    }

    @Override
    public void acknowledge(final FeedEntryId entryId) {
        redisGuard.callOrThrow(USE, () -> redisTemplate.opsForStream().acknowledge(streamProperties.key(), streamProperties.group(), entryId.value()));
    }

    @Override
    public void deadLetter(final FeedDelivery delivery) {
        final FeedEntry entry = delivery.entry();
        moveToDead(entry.entryId(), FeedEventToStreamFieldsMapper.toFields(entry.event()), delivery.previousDeliveries(), "max deliveries reached", "max_deliveries");
    }

    private List<StreamMessage<String, String>> read() {

        final XReadArgs args = new XReadArgs()
                .count(consumerProperties.batchSize())
                .block(consumerProperties.block())
                .claim(consumerProperties.claimIdle());

        try {
            return redis.blockingSync().xreadgroup(consumer, args, XReadArgs.StreamOffset.lastConsumed(streamProperties.key()));
        } catch (final RedisCommandExecutionException e) {

            if (!RedisErrorReply.hasCode(e, RedisErrorReply.NOGROUP)) {
                throw e;
            }

            log.warn("Feed stream group missing key={} group={}, recreating it", streamProperties.key(), streamProperties.group());
            setup.prepare();
            return List.of();
        }
    }

    private void moveToDead(final FeedEntryId entryId,
                            final Map<String, String> fields,
                            final long previousDeliveries,
                            final String reason,
                            final String reasonTag) {

        final Map<String, String> deadFields = new LinkedHashMap<>();

        deadFields.put(SOURCE_ID, entryId.value());
        deadFields.put(DELIVERIES, String.valueOf(previousDeliveries + 1));
        deadFields.put(REASON, reason);
        deadFields.putAll(fields);

        final List<String> args = new ArrayList<>();
        args.add(streamProperties.group());
        args.add(entryId.value());
        args.add(String.valueOf(streamProperties.deadMaxLength()));

        deadFields.forEach((name, value) -> {
            args.add(name);
            args.add(value);
        });

        final String deadId = redisGuard.callOrThrow(USE, () -> redisTemplate.execute(DEAD_LETTER,
                List.of(streamProperties.key(), streamProperties.deadKey()), args.toArray()));

        if (deadId == null) {
            log.debug("Feed entry already acknowledged, not moved to dead stream entryId={}", entryId.value());
            return;
        }

        meterRegistry.counter(DEAD_COUNTER, "reason", reasonTag).increment();
    }
}
