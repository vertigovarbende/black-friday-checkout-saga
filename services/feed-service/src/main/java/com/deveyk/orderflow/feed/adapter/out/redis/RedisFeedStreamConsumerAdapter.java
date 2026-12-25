package com.deveyk.orderflow.feed.adapter.out.redis;

import com.deveyk.orderflow.feed.application.feed.model.FeedDelivery;
import com.deveyk.orderflow.feed.application.feed.port.FeedStreamConsumerPort;
import com.deveyk.orderflow.feed.config.FeedConsumerProperties;
import com.deveyk.orderflow.feed.config.FeedStreamProperties;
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

// XREADGROUP GROUP feed <ad> COUNT n BLOCK ms CLAIM ms STREAMS <akış> > (deney 12.3 b). Ayrı sweeper ve açılışta "0"
// okuması yok: CLAIM kendi bekleyenlerimizi de eşikten sonra getirir.
@Slf4j
@Component
class RedisFeedStreamConsumerAdapter implements FeedStreamConsumerPort {

    static final String USE = "feed-consumer";
    static final String DEAD_COUNTER = "orderflow.feed.events.dead";

    static final String DEAD_LETTER_SCRIPT = "redis/feed-dead-letter.lua";
    private static final RedisScript<String> DEAD_LETTER = RedisScript.of(new ClassPathResource(DEAD_LETTER_SCRIPT), String.class);

    static final String SOURCE_ID = "sourceId";
    static final String DELIVERIES = "deliveries";
    static final String REASON = "deadReason";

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
                deliveries.add(new FeedDelivery(entryId, FeedStreamFields.toEvent(message.getBody()), previousDeliveries));
            } catch (final RuntimeException e) {
                log.warn("Unreadable feed entry moved to dead stream entryId={}: {}", entryId.value(), e.getMessage());
                moveToDead(entryId, message.getBody(), previousDeliveries, "unreadable: " + e.getMessage(), "unreadable");
            }
        }

        return deliveries;
    }

    @Override
    public void acknowledge(final FeedEntryId entryId) {
        redisGuard.callOrThrow(USE, () -> redis.sync().xack(streamProperties.key(), streamProperties.group(), entryId.value()));
    }

    @Override
    public void deadLetter(final FeedDelivery delivery) {
        moveToDead(delivery.entryId(), FeedStreamFields.of(delivery.event()), delivery.previousDeliveries(),
                "max deliveries reached", "max_deliveries");
    }

    // Redis boş açılıp akışı XADD yeniden kurduysa group yoktur (NOGROUP): hazırlık group'u 0'dan yeniden kurar.
    private List<StreamMessage<String, String>> read() {

        final XReadArgs args = new XReadArgs()
                .count(consumerProperties.batchSize())
                .block(consumerProperties.block())
                .claim(consumerProperties.claimIdle());

        try {
            return redis.blockingSync().xreadgroup(consumer, args, XReadArgs.StreamOffset.lastConsumed(streamProperties.key()));
        } catch (final RedisCommandExecutionException e) {
            if (e.getMessage() == null || !e.getMessage().startsWith("NOGROUP")) {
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

        redisGuard.callOrThrow(USE, () -> redisTemplate.execute(DEAD_LETTER,
                List.of(streamProperties.key(), streamProperties.deadKey()), args.toArray()));
        meterRegistry.counter(DEAD_COUNTER, "reason", reasonTag).increment();
    }
}
