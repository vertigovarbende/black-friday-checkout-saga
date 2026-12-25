package com.deveyk.orderflow.feed.adapter.in.scheduling;

import com.deveyk.orderflow.feed.config.FeedLiveProperties;
import com.deveyk.orderflow.feed.config.FeedStreamProperties;
import com.deveyk.orderflow.feed.testsupport.FeedTestContainerConfiguration;
import com.deveyk.orderflow.feed.testsupport.FeedValidTestData;
import com.deveyk.orderflow.feed.testsupport.builder.FeedKafkaEvents;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentCapturedPayload;
import io.lettuce.core.RedisClient;
import io.lettuce.core.pubsub.RedisPubSubAdapter;
import io.lettuce.core.pubsub.StatefulRedisPubSubConnection;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;

// Uçtan uca: Kafka → akış → döngünün bir turu → Pub/Sub kanalı. Döngü testlerde kapalı; tur elle çalıştırılır.
class FeedStreamConsumerIT extends FeedTestContainerConfiguration {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    @Autowired
    private FeedStreamConsumer consumer;

    @Autowired
    private LettuceConnectionFactory connectionFactory;

    @Autowired
    private StringRedisTemplate redis;

    @Autowired
    private FeedStreamProperties streamProperties;

    @Autowired
    private FeedLiveProperties liveProperties;

    @Autowired
    private JsonMapper jsonMapper;

    private final List<String> received = new CopyOnWriteArrayList<>();
    private StatefulRedisPubSubConnection<String, String> subscription;

    @BeforeEach
    void subscribe() {
        subscription = ((RedisClient) connectionFactory.getRequiredNativeClient()).connectPubSub();
        subscription.addListener(new RedisPubSubAdapter<>() {
            @Override
            public void message(final String channel, final String message) {
                received.add(message);
            }
        });
        subscription.sync().subscribe(liveProperties.channel());
    }

    @AfterEach
    void unsubscribe() {
        subscription.close();
    }

    @Test
    @DisplayName("Kafka'dan gelen olay akıştan okunup kanala stream id'siyle yayınlanır ve onaylanır")
    void givenEventInKafka_whenConsumerPolls_thenBroadcastWithEntryIdAndAcknowledged() {
        // Given
        final UUID eventId = UUID.randomUUID();
        final OrderflowEvent<PaymentCapturedPayload> event = FeedKafkaEvents.paymentCaptured(eventId, FeedValidTestData.Order.ID);

        // When
        messagePublisher.publishEvent(TopicNames.PAYMENT_CAPTURED, event);

        // Then: group FLUSHDB ile silindi; ilk tur onu yeniden kurar, sonraki turlar kaydı okur
        Awaitility.await("event broadcast on the live channel")
                .atMost(TIMEOUT)
                .until(() -> {
                    consumer.pollOnce();
                    return !received.isEmpty();
                });

        final JsonNode message = jsonMapper.readTree(received.getFirst());
        final String entryId = redis.opsForStream().range(streamProperties.key(), Range.unbounded())
                .getFirst()
                .getId()
                .getValue();

        assertThat(message.get("id").asString()).isEqualTo(entryId);
        assertThat(message.get("eventId").asString()).isEqualTo(eventId.toString());
        assertThat(message.get("type").asString()).isEqualTo("PAYMENT_CAPTURED");
        assertThat(message.get("amount").asString()).isEqualTo("514.80");
        assertThat(redis.opsForStream().pending(streamProperties.key(), streamProperties.group()).getTotalPendingMessages()).isZero();
    }
}
