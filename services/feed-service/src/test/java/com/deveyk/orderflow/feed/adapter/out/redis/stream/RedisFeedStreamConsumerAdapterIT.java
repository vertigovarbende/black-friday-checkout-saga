package com.deveyk.orderflow.feed.adapter.out.redis.stream;

import com.deveyk.orderflow.feed.application.feed.model.FeedDelivery;
import com.deveyk.orderflow.feed.config.properties.FeedStreamProperties;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEntryId;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEvent;
import com.deveyk.orderflow.feed.testsupport.FeedTestContainerConfiguration;
import com.deveyk.orderflow.feed.testsupport.builder.FeedEventBuilder;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.StreamRecords;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.TestPropertySource;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

// Devralma eşiği 1 sn: bekleyen kaydın yeniden gelmesi testte beklenebilsin.
@TestPropertySource(properties = "orderflow.feed.consumer.claim-idle=1s")
class RedisFeedStreamConsumerAdapterIT extends FeedTestContainerConfiguration {

    private static final Duration TIMEOUT = Duration.ofSeconds(15);

    @Autowired
    private RedisFeedStreamConsumerAdapter consumer;

    @Autowired
    private RedisFeedStreamAdapter feedStream;

    @Autowired
    private FeedStreamSetup setup;

    @Autowired
    private StringRedisTemplate redis;

    @Autowired
    private FeedStreamProperties properties;

    @BeforeEach
    void prepareStream() {
        setup.prepare();
    }

    @Test
    @DisplayName("Yeni kayıtlar teslim sayısı 0 ile gelir; onaylanınca bekleyen kalmaz")
    void givenAppendedEvents_whenPollAndAcknowledge_thenNothingPending() {
        // Given
        final FeedEvent first = new FeedEventBuilder()
                .withValidValues()
                .build();

        final FeedEvent second = new FeedEventBuilder()
                .withValidValues()
                .build();

        feedStream.append(first);
        feedStream.append(second);

        // When
        final List<FeedDelivery> deliveries = consumer.poll();
        deliveries.forEach(delivery -> consumer.acknowledge(delivery.entry().entryId()));

        // Then
        assertThat(deliveries).extracting(delivery -> delivery.entry().event().getEventId()).containsExactly(first.getEventId(), second.getEventId());
        assertThat(deliveries).extracting(FeedDelivery::previousDeliveries).containsOnly(0L);
        assertThat(pendingCount()).isZero();
    }

    @Test
    @DisplayName("Onaylanmayan kayıt eşikten sonra yeniden gelir, önceki teslim sayısıyla (XREADGROUP CLAIM, deney 12.3 b)")
    void givenUnacknowledgedDelivery_whenPollAfterClaimIdle_thenClaimedAgain() {
        // Given
        final FeedEntryId entryId = feedStream.append(new FeedEventBuilder()
                .withValidValues()
                .build());
        consumer.poll();

        // When
        final List<FeedDelivery> again = Awaitility.await("entry claimed again")
                .atMost(TIMEOUT)
                .until(() -> consumer.poll(), deliveries -> !deliveries.isEmpty());

        // Then
        assertThat(again).singleElement().satisfies(delivery -> {
            assertThat(delivery.entry().entryId()).isEqualTo(entryId);
            assertThat(delivery.previousDeliveries()).isEqualTo(1L);
        });
    }

    @Test
    @DisplayName("Dead stream'e taşınan kayıt kaynağı ve teslim sayısıyla yazılır, bekleyen kalmaz")
    void givenDelivery_whenDeadLetter_thenInDeadStreamAndNotPending() {
        // Given
        final FeedEntryId entryId = feedStream.append(new FeedEventBuilder()
                .withValidValues()
                .build());
        final FeedDelivery delivery = consumer.poll().getFirst();

        // When
        consumer.deadLetter(delivery);

        // Then
        assertThat(deadRecords()).singleElement().satisfies(record -> assertThat(record.getValue())
                .containsEntry(RedisFeedStreamConsumerAdapter.SOURCE_ID, entryId.value())
                .containsEntry(RedisFeedStreamConsumerAdapter.DELIVERIES, "1")
                .containsEntry(RedisFeedStreamConsumerAdapter.REASON, "max deliveries reached")
                .containsEntry(FeedStreamFields.EVENT_ID, delivery.entry().event().getEventId().toString()));
        assertThat(pendingCount()).isZero();
    }

    @Test
    @DisplayName("Aynı kayıt ikinci kez dead stream'e taşınırsa (Lettuce'un yeniden gönderimi, deney 7.6) dead stream'de tek kayıt olur")
    void givenDeadLetteredDelivery_whenDeadLetterAgain_thenSingleDeadRecord() {
        // Given
        feedStream.append(new FeedEventBuilder()
                .withValidValues()
                .build());
        final FeedDelivery delivery = consumer.poll().getFirst();
        consumer.deadLetter(delivery);

        // When
        consumer.deadLetter(delivery);

        // Then
        assertThat(deadRecords()).hasSize(1);
        assertThat(pendingCount()).isZero();
    }

    @Test
    @DisplayName("Okunamayan kayıt teslim edilmez, sebebiyle dead stream'e taşınır")
    void givenUnreadableEntry_whenPoll_thenMovedToDeadStream() {
        // Given
        redis.opsForStream().add(StreamRecords.newRecord().in(properties.key()).ofMap(Map.of(FeedStreamFields.TYPE, "BROKEN")));

        // When
        final List<FeedDelivery> deliveries = consumer.poll();

        // Then
        assertThat(deliveries).isEmpty();
        assertThat(deadRecords()).singleElement().satisfies(record -> assertThat(String.valueOf(record.getValue().get(RedisFeedStreamConsumerAdapter.REASON)))
                .startsWith("unreadable"));
        assertThat(pendingCount()).isZero();
    }

    @Test
    @DisplayName("Group yoksa (Redis boş açıldı, akışı XADD yeniden kurdu) yeniden kurulur ve aradaki kayıt da teslim edilir")
    void givenStreamRecreatedWithoutGroup_whenPoll_thenGroupRecreatedFromStart() {
        // Given
        redis.delete(properties.key());
        final FeedEntryId entryId = feedStream.append(new FeedEventBuilder()
                .withValidValues()
                .build());

        // When
        final List<FeedDelivery> first = consumer.poll();
        final List<FeedDelivery> second = consumer.poll();

        // Then
        assertThat(first).isEmpty();
        assertThat(second).extracting(delivery -> delivery.entry().entryId()).containsExactly(entryId);
    }

    private long pendingCount() {
        return redis.opsForStream().pending(properties.key(), properties.group()).getTotalPendingMessages();
    }

    private List<MapRecord<String, Object, Object>> deadRecords() {
        return redis.opsForStream().range(properties.deadKey(), Range.unbounded());
    }
}
