package com.deveyk.orderflow.feed.adapter.out.redis.stream;

import com.deveyk.orderflow.feed.application.feed.port.FeedStreamPort;
import com.deveyk.orderflow.feed.config.properties.FeedStreamProperties;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEntryId;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEvent;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEventType;
import com.deveyk.orderflow.feed.testsupport.FeedTestContainerConfiguration;
import com.deveyk.orderflow.feed.testsupport.FeedValidTestData;
import com.deveyk.orderflow.feed.testsupport.builder.FeedEventBuilder;
import com.deveyk.orderflow.feed.testsupport.contract.FeedStreamPortContract;
import com.deveyk.orderflow.shared.redis.exception.RedisUnavailableException;
import com.deveyk.orderflow.shared.testsupport.container.OrderflowContainers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.annotation.DirtiesContext;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RedisFeedStreamAdapterContractIT extends FeedTestContainerConfiguration implements FeedStreamPortContract {

    @Autowired
    private RedisFeedStreamAdapter adapter;

    @Autowired
    private StringRedisTemplate redis;

    @Autowired
    private FeedStreamProperties properties;

    @Override
    public FeedStreamPort feedStreamPort() {
        return adapter;
    }

    // Sözleşmenin dışında, sadece Redis adapter'ına özgü.
    @Test
    @DisplayName("Kayıt akışa düz alanlarla yazılır; iptalde tutar yok, sebep var")
    void givenEvents_whenAppend_thenFlatFieldsInStream() {
        // Given
        final FeedEvent created = new FeedEventBuilder()
                .withValidValues()
                .build();

        final FeedEvent cancelled = new FeedEventBuilder()
                .withValidValues()
                .withType(FeedEventType.ORDER_CANCELLED)
                .build();

        // When
        final FeedEntryId createdId = adapter.append(created);
        final FeedEntryId cancelledId = adapter.append(cancelled);

        // Then
        final List<MapRecord<String, Object, Object>> records = redis.opsForStream().range(properties.key(), Range.unbounded());
        assertThat(records).extracting(record -> record.getId().getValue()).containsExactly(createdId.value(), cancelledId.value());

        assertThat(records.getFirst().getValue()).isEqualTo(Map.of(
                FeedStreamFields.EVENT_ID, created.getEventId().toString(),
                FeedStreamFields.TYPE, "ORDER_CREATED",
                FeedStreamFields.ORDER_ID, FeedValidTestData.Order.ID.toString(),
                FeedStreamFields.AMOUNT, "514.80",
                FeedStreamFields.CURRENCY, "TRY",
                FeedStreamFields.OCCURRED_AT, FeedValidTestData.NOW.toString())
        );

        assertThat(records.getLast().getValue())
                .containsEntry(FeedStreamFields.TYPE, "ORDER_CANCELLED")
                .containsEntry(FeedStreamFields.REASON, FeedValidTestData.CANCELLATION_REASON)
                .doesNotContainKeys(FeedStreamFields.AMOUNT, FeedStreamFields.CURRENCY);
    }

    @Test
    @DisplayName("Aynı event ikinci kez gelince akışın uzunluğu değişmez")
    void givenSameEventTwice_whenAppend_thenStreamHasOneEntry() {
        // Given
        final FeedEvent event = new FeedEventBuilder()
                .withValidValues()
                .withEventId(UUID.randomUUID())
                .build();

        // When
        adapter.append(event);
        adapter.append(event);

        // Then
        assertThat(redis.opsForStream().size(properties.key())).isEqualTo(1L);
    }

    // Devre kesicinin açık durumu context'te kalır: sonraki testler açık devreyle başlamasın diye context yeniden kurulur.
    @Test
    @DirtiesContext
    @DisplayName("Redis donunca yazma RedisUnavailableException fırlatır (fail-closed: Kafka'da retry, sonra DLT)")
    void givenRedisPaused_whenAppend_thenRedisUnavailable() {
        // Given
        final FeedEvent event = new FeedEventBuilder()
                .withValidValues()
                .build();

        OrderflowContainers.pause(REDIS);

        try {
            // When / Then
            assertThatThrownBy(() -> adapter.append(event)).isInstanceOf(RedisUnavailableException.class);
        } finally {
            OrderflowContainers.unpause(REDIS);
        }
    }
}
