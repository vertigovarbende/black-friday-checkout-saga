package com.deveyk.orderflow.feed.adapter.in.scheduling;

import com.deveyk.orderflow.feed.application.feed.model.FeedEntry;
import com.deveyk.orderflow.feed.application.feed.port.FeedLivePort;
import com.deveyk.orderflow.feed.config.properties.FeedStreamProperties;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEventType;
import com.deveyk.orderflow.feed.testsupport.FeedTestContainerConfiguration;
import com.deveyk.orderflow.feed.testsupport.FeedValidTestData;
import com.deveyk.orderflow.feed.testsupport.builder.FeedKafkaEvents;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentCapturedPayload;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;

// Kafka → akış → döngünün bir turu → Pub/Sub kanalı → aboneliğin listener'ı. Döngü testlerde kapalı; tur elle çalıştırılır.
class FeedStreamConsumerIT extends FeedTestContainerConfiguration {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    @Autowired
    private FeedStreamConsumer consumer;

    @Autowired
    private FeedLivePort feedLivePort;

    @Autowired
    private StringRedisTemplate redis;

    @Autowired
    private FeedStreamProperties streamProperties;

    private final List<FeedEntry> received = new CopyOnWriteArrayList<>();

    @BeforeEach
    void subscribe() {
        feedLivePort.subscribe(received::add);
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

        final FeedEntry entry = received.getFirst();
        final String entryId = redis.opsForStream().range(streamProperties.key(), Range.unbounded())
                .getFirst()
                .getId()
                .getValue();

        assertThat(entry.entryId().value()).isEqualTo(entryId);
        assertThat(entry.event().getEventId()).isEqualTo(eventId);
        assertThat(entry.event().getType()).isEqualTo(FeedEventType.PAYMENT_CAPTURED);
        assertThat(entry.event().getAmount()).contains(FeedValidTestData.AMOUNT);
        assertThat(redis.opsForStream().pending(streamProperties.key(), streamProperties.group()).getTotalPendingMessages()).isZero();
    }
}
