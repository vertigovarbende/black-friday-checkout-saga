package com.deveyk.orderflow.feed.adapter.out.redis.pubsub;

import ch.qos.logback.classic.Level;
import com.deveyk.orderflow.feed.application.feed.model.FeedEntry;
import com.deveyk.orderflow.feed.config.properties.FeedLiveProperties;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEntryId;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEvent;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEventType;
import com.deveyk.orderflow.feed.testsupport.FeedTestContainerConfiguration;
import com.deveyk.orderflow.feed.testsupport.builder.FeedEventBuilder;
import com.deveyk.orderflow.shared.testsupport.container.OrderflowContainers;
import io.micrometer.core.instrument.MeterRegistry;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;

class RedisFeedLiveAdapterIT extends FeedTestContainerConfiguration {

    private static final Duration TIMEOUT = Duration.ofSeconds(15);

    @Autowired
    private RedisFeedLiveAdapter live;

    @Autowired
    private RedisFeedBroadcastAdapter broadcast;

    @Autowired
    private StringRedisTemplate redis;

    @Autowired
    private FeedLiveProperties properties;

    @Autowired
    private MeterRegistry meterRegistry;

    private final List<FeedEntry> received = new CopyOnWriteArrayList<>();

    @BeforeEach
    void subscribe() {
        live.subscribe(received::add);

        Awaitility.await("live channel subscribed")
                .atMost(TIMEOUT)
                .until(live::isSubscribed);
    }

    @Test
    @DisplayName("Kanala yayınlanan olay listener'a stream id'si ve alanlarıyla gelir")
    void givenBroadcast_whenMessageArrives_thenListenerGetsEntry() {
        // Given
        final FeedEntryId entryId = new FeedEntryId("1700000000000-0");
        final FeedEvent event = new FeedEventBuilder()
                .withValidValues()
                .withType(FeedEventType.PAYMENT_CAPTURED)
                .build();

        // When
        broadcast.publish(new FeedEntry(entryId, event));

        // Then
        Awaitility.await("entry received")
                .atMost(TIMEOUT)
                .until(() -> !received.isEmpty());

        final FeedEntry entry = received.getFirst();
        assertThat(entry.entryId()).isEqualTo(entryId);
        assertThat(entry.event().getEventId()).isEqualTo(event.getEventId());
        assertThat(entry.event().getType()).isEqualTo(FeedEventType.PAYMENT_CAPTURED);
        assertThat(entry.event().getAmount()).isEqualTo(event.getAmount());
    }

    @Test
    @DisplayName("Okunamayan mesaj atlanır ve sayılır, listener'a gitmez")
    void givenUnreadableMessage_whenMessageArrives_thenSkippedAndCounted() {
        // Given
        final double before = meterRegistry.counter(RedisFeedLiveAdapter.UNREADABLE_COUNTER).count();

        // When
        redis.convertAndSend(properties.channel(), "not json");

        // Then
        Awaitility.await("unreadable message counted")
                .atMost(TIMEOUT)
                .until(() -> meterRegistry.counter(RedisFeedLiveAdapter.UNREADABLE_COUNTER).count() > before);

        assertThat(received).isEmpty();
    }

    @Test
    @DisplayName("Abonelik bağlantısı öldürülünce Lettuce yeniden abone olur; INFO + sayaç, sonra yayınlar yine gelir (deney 11.1)")
    void givenSubscriptionKilled_whenLettuceReconnects_thenResubscribedAndReceivesAgain() {
        // Given
        final double before = meterRegistry.counter(RedisFeedLiveAdapter.RESUBSCRIBED_COUNTER).count();

        // When: önbellekteki başka context'lerin abonelikleri de aynı adı taşır, hepsi kapanır
        final int killed = OrderflowContainers.killRedisClients(REDIS, RedisFeedLiveAdapter.CLIENT_NAME);

        // Then
        assertThat(killed).isPositive();

        Awaitility.await("resubscribed")
                .atMost(TIMEOUT)
                .until(() -> meterRegistry.counter(RedisFeedLiveAdapter.RESUBSCRIBED_COUNTER).count() > before);

        assertThat(logTracker.findMessage(Level.INFO, "Feed live channel resubscribed")).isPresent();

        final FeedEvent event = new FeedEventBuilder()
                .withValidValues()
                .build();
        broadcast.publish(new FeedEntry(new FeedEntryId("1700000000001-0"), event));

        Awaitility.await("entry received after resubscription")
                .atMost(TIMEOUT)
                .until(() -> !received.isEmpty());
    }
}
