package com.deveyk.orderflow.feed.adapter.in.web.sse;

import com.deveyk.orderflow.feed.application.feed.model.FeedEntry;
import com.deveyk.orderflow.feed.config.properties.FeedSseProperties;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEntryId;
import com.deveyk.orderflow.feed.testsupport.builder.FeedEventBuilder;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class FeedSseConnectionTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(5);
    private static final Duration NO_HEARTBEAT = Duration.ofHours(1);

    private RecordingSink sink;
    private Counter dropped;
    private AtomicInteger closedCallbacks;

    @BeforeEach
    void setUp() {
        sink = new RecordingSink();
        dropped = new SimpleMeterRegistry().counter(FeedSseConnectionRegistry.DROPPED_COUNTER);
        closedCallbacks = new AtomicInteger();
    }

    @Test
    @DisplayName("Kuyruk doluyken gelen olay düşürülür ve sayılır; art arda sınır kadar düşürülünce bağlantı kapatılmalı")
    void givenFullQueue_whenOffer_thenDroppedAndEvictedAtLimit() {
        // Given
        final FeedSseConnection connection = connection(null, 2, 3, NO_HEARTBEAT);
        connection.offer(entry("1-0"));
        connection.offer(entry("2-0"));

        // When
        final boolean third = connection.offer(entry("3-0"));
        final boolean fourth = connection.offer(entry("4-0"));
        final boolean fifth = connection.offer(entry("5-0"));

        // Then
        assertThat(third).isTrue();
        assertThat(fourth).isTrue();
        assertThat(fifth).isFalse();
        assertThat(dropped.count()).isEqualTo(3);
    }

    @Test
    @DisplayName("Önce geri verilenler gider; canlıdan gelip geri verilenlerin içinde kalan olay ikinci kez gitmez")
    void givenReplayAndOverlappingLive_whenStart_thenReplayFirstWithoutDuplicates() {
        // Given
        final FeedSseConnection connection = connection(new FeedEntryId("1-0"), 10, 3, NO_HEARTBEAT);
        connection.offer(entry("2-0"));
        connection.offer(entry("3-0"));

        // When
        connection.start(() -> List.of(entry("2-0")));

        // Then
        Awaitility.await("live entry sent")
                .atMost(TIMEOUT)
                .until(() -> sink.sentIds().contains("3-0"));

        assertThat(sink.comments()).first().isEqualTo(FeedSseConnection.CONNECTED);
        assertThat(sink.sentIds()).containsExactly("2-0", "3-0");
        connection.close();
    }

    @Test
    @DisplayName("Geri verme yoksa canlı olaylar geldiği sırayla gider; replikalar arasında sıra yok (09 §8)")
    void givenNoReplay_whenLiveOutOfOrder_thenSentInArrivalOrder() {
        // Given
        final FeedSseConnection connection = connection(null, 10, 3, NO_HEARTBEAT);
        connection.offer(entry("5-0"));
        connection.offer(entry("4-0"));

        // When
        connection.start(List::of);

        // Then
        Awaitility.await("both live entries sent")
                .atMost(TIMEOUT)
                .until(() -> sink.sentIds().size() == 2);

        assertThat(sink.sentIds()).containsExactly("5-0", "4-0");
        connection.close();
    }

    @Test
    @DisplayName("Boşta kalan bağlantıya heartbeat yorumu gider")
    void givenIdleConnection_whenHeartbeatElapses_thenHeartbeatComment() {
        // Given
        final FeedSseConnection connection = connection(null, 10, 3, Duration.ofMillis(50));

        // When
        connection.start(List::of);

        // Then
        Awaitility.await("heartbeat sent")
                .atMost(TIMEOUT)
                .until(() -> sink.comments().contains(FeedSseConnection.HEARTBEAT));

        connection.close();
    }

    @Test
    @DisplayName("İstemci gidince (yazma hatası) bağlantı kendini kapatır ve kaydını siler")
    void givenClientGone_whenSendFails_thenConnectionClosed() {
        // Given
        final FeedSseConnection connection = connection(null, 10, 3, NO_HEARTBEAT);
        sink.failSends();
        connection.offer(entry("1-0"));

        // When
        connection.start(List::of);

        // Then
        Awaitility.await("connection closed")
                .atMost(TIMEOUT)
                .until(() -> closedCallbacks.get() == 1);

        assertThat(sink.closes()).isEqualTo(1);
    }

    @Test
    @DisplayName("Bağlantıyı ikinci kez kapatmak bir şey yapmaz")
    void givenClosedConnection_whenCloseAgain_thenNothingHappens() {
        // Given
        final FeedSseConnection connection = connection(null, 10, 3, NO_HEARTBEAT);
        connection.close();

        // When
        connection.close();

        // Then
        assertThat(sink.closes()).isEqualTo(1);
        assertThat(closedCallbacks.get()).isEqualTo(1);
    }

    private FeedSseConnection connection(final FeedEntryId lastEventId,
                                         final int queueCapacity,
                                         final int maxConsecutiveDrops,
                                         final Duration heartbeat) {

        final FeedSseProperties properties = new FeedSseProperties(queueCapacity, maxConsecutiveDrops, heartbeat, Duration.ofMinutes(30), 1000, 20);
        return new FeedSseConnection(sink, lastEventId, properties, dropped, closed -> closedCallbacks.incrementAndGet());
    }

    private static FeedEntry entry(final String id) {
        return new FeedEntry(new FeedEntryId(id), new FeedEventBuilder()
                .withValidValues()
                .build());
    }

    private static final class RecordingSink implements FeedSseSink {

        private final List<String> sentIds = new CopyOnWriteArrayList<>();
        private final List<String> comments = new CopyOnWriteArrayList<>();
        private final AtomicInteger closes = new AtomicInteger();
        private volatile boolean failSends;

        @Override
        public void send(final FeedEntry entry) throws IOException {
            if (failSends) {
                throw new IOException("client gone");
            }
            sentIds.add(entry.entryId().value());
        }

        @Override
        public void comment(final String text) {
            comments.add(text);
        }

        @Override
        public void close() {
            closes.incrementAndGet();
        }

        void failSends() {
            failSends = true;
        }

        List<String> sentIds() {
            return List.copyOf(sentIds);
        }

        List<String> comments() {
            return List.copyOf(comments);
        }

        int closes() {
            return closes.get();
        }
    }
}
