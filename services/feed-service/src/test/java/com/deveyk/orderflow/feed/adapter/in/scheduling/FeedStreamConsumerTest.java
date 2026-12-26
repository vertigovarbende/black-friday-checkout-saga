package com.deveyk.orderflow.feed.adapter.in.scheduling;

import ch.qos.logback.classic.Level;
import com.deveyk.orderflow.feed.application.feed.handler.BroadcastFeedEventUseCaseHandler;
import com.deveyk.orderflow.feed.application.feed.model.FeedDelivery;
import com.deveyk.orderflow.feed.application.feed.model.FeedEntry;
import com.deveyk.orderflow.feed.config.properties.FeedConsumerProperties;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEntryId;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEvent;
import com.deveyk.orderflow.feed.testsupport.builder.FeedEventBuilder;
import com.deveyk.orderflow.feed.testsupport.fake.InMemoryFeedBroadcastAdapter;
import com.deveyk.orderflow.feed.testsupport.fake.InMemoryFeedStreamConsumerAdapter;
import com.deveyk.orderflow.shared.redis.exception.RedisUnavailableException;
import com.deveyk.orderflow.shared.testsupport.OrderflowUnitTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FeedStreamConsumerTest extends OrderflowUnitTest {

    private static final int MAX_DELIVERIES = 3;

    private InMemoryFeedStreamConsumerAdapter feedStream;
    private InMemoryFeedBroadcastAdapter broadcast;
    private FeedStreamConsumer consumer;

    @BeforeEach
    void setUpConsumer() {
        feedStream = new InMemoryFeedStreamConsumerAdapter();
        broadcast = new InMemoryFeedBroadcastAdapter();
        consumer = new FeedStreamConsumer(feedStream, new BroadcastFeedEventUseCaseHandler(broadcast), properties());
    }

    @Test
    @DisplayName("Teslim edilen kayıt yayınlanır ve onaylanır")
    void givenDelivery_whenPollOnce_thenBroadcastAndAcknowledged() {
        // Given
        final FeedDelivery delivery = delivery("1-0", 0);
        feedStream.deliverOnNextPoll(delivery);

        // When
        final int processed = consumer.pollOnce();

        // Then
        assertThat(processed).isEqualTo(1);
        assertThat(broadcast.published()).containsExactly(delivery.entry().entryId());
        assertThat(feedStream.acknowledged()).containsExactly(delivery.entry().entryId());
    }

    @Test
    @DisplayName("Teslim sınırına ulaşan kayıt yayınlanmaz, dead stream'e taşınır (deney 12.4)")
    void givenDeliveryAtLimit_whenPollOnce_thenDeadLettered() {
        // Given
        final FeedDelivery poison = delivery("2-0", MAX_DELIVERIES);
        final FeedDelivery healthy = delivery("3-0", 1);
        feedStream.deliverOnNextPoll(poison, healthy);

        // When
        consumer.pollOnce();

        // Then
        assertThat(feedStream.deadLettered()).containsExactly(poison);
        assertThat(broadcast.published()).containsExactly(healthy.entry().entryId());
        assertThat(feedStream.acknowledged()).containsExactly(healthy.entry().entryId());
        assertThat(logTracker.findMessage(Level.WARN, "Feed event moved to dead stream entryId=2-0")).isPresent();
    }

    @Test
    @DisplayName("Yayınlanamayan kayıt onaylanmaz, bekler; sıradaki kayıt yine işlenir")
    void givenBroadcastFails_whenPollOnce_thenLeftPendingAndNextProcessed() {
        // Given
        final FeedDelivery failing = delivery("4-0", 0);
        final FeedDelivery next = delivery("5-0", 0);
        feedStream.deliverOnNextPoll(failing, next);
        broadcast.failNextWith(new IllegalStateException("boom"));

        // When
        consumer.pollOnce();

        // Then
        assertThat(feedStream.acknowledged()).containsExactly(next.entry().entryId());
        assertThat(logTracker.findMessage(Level.WARN, "Feed event broadcast failed, left pending entryId=4-0")).isPresent();
    }

    @Test
    @DisplayName("Yayın sırasında Redis yoksa kayıt onaylanmaz ve hata döngüye çıkar (beklemeyle tekrar)")
    void givenRedisUnavailableDuringBroadcast_whenPollOnce_thenThrownAndNotAcknowledged() {
        // Given
        feedStream.deliverOnNextPoll(delivery("6-0", 0));
        broadcast.failNextWith(new RedisUnavailableException("feed-broadcast"));

        // When / Then
        assertThatThrownBy(() -> consumer.pollOnce()).isInstanceOf(RedisUnavailableException.class);
        assertThat(feedStream.acknowledged()).isEmpty();
    }

    private static FeedDelivery delivery(final String entryId, final long previousDeliveries) {
        final FeedEvent event = new FeedEventBuilder()
                .withValidValues()
                .build();

        return new FeedDelivery(new FeedEntry(new FeedEntryId(entryId), event), previousDeliveries);
    }

    private static FeedConsumerProperties properties() {
        return new FeedConsumerProperties(false, "test", 100, Duration.ofSeconds(2), Duration.ofSeconds(30), MAX_DELIVERIES,
                Duration.ofSeconds(1), Duration.ofSeconds(30));
    }
}
