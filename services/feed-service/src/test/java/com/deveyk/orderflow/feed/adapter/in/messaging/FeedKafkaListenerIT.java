package com.deveyk.orderflow.feed.adapter.in.messaging;

import com.deveyk.orderflow.feed.config.properties.FeedStreamProperties;
import com.deveyk.orderflow.feed.testsupport.FeedTestContainerConfiguration;
import com.deveyk.orderflow.feed.testsupport.FeedValidTestData;
import com.deveyk.orderflow.feed.testsupport.builder.FeedKafkaEvents;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCreatedPayload;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class FeedKafkaListenerIT extends FeedTestContainerConfiguration {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    @Autowired
    private StringRedisTemplate redis;

    @Autowired
    private FeedStreamProperties properties;

    @ParameterizedTest(name = "{0}")
    @MethodSource("topics")
    @DisplayName("Dinlenen event akışa eventId'si ve tipiyle yazılır")
    void givenEvent_whenConsumed_thenRecordedInStream(final BiFunction<UUID, UUID, OrderflowEvent<?>> event,
                                                       final String topic,
                                                       final String type) {
        // Given
        final UUID eventId = UUID.randomUUID();

        // When
        messagePublisher.publishEvent(topic, event.apply(eventId, FeedValidTestData.Order.ID));

        // Then
        final MapRecord<String, Object, Object> record = awaitEntries(1).getFirst();
        assertThat(record.getValue())
                .containsEntry("eventId", eventId.toString())
                .containsEntry("type", type)
                .containsEntry("orderId", FeedValidTestData.Order.ID.toString());
    }

    @Test
    @DisplayName("Kafka aynı event'i iki kez teslim ederse akışa bir kez yazılır (XADD IDMP)")
    void givenSameEventPublishedTwice_whenConsumed_thenRecordedOnce() {
        // Given
        final OrderflowEvent<OrderCreatedPayload> event = FeedKafkaEvents.orderCreated(UUID.randomUUID(), FeedValidTestData.Order.ID);
        final OrderflowEvent<OrderCreatedPayload> marker = FeedKafkaEvents.orderCreated(UUID.randomUUID(), FeedValidTestData.Order.ID);

        // When
        messagePublisher.publishEvent(TopicNames.ORDER_CREATED, event);
        messagePublisher.publishEvent(TopicNames.ORDER_CREATED, event);
        messagePublisher.publishEvent(TopicNames.ORDER_CREATED, marker);

        // Then: aynı sipariş, aynı partition, sıra korunur; işaretçi tekrardan sonra geldi ve tekrar eklenmemişti
        final List<MapRecord<String, Object, Object>> records = awaitEntries(2);
        assertThat(records).extracting(record -> record.getValue().get("eventId"))
                .containsExactly(event.metadata().eventId().toString(), marker.metadata().eventId().toString());
    }

    private List<MapRecord<String, Object, Object>> awaitEntries(final int count) {
        return Awaitility.await("%d entries in the feed stream".formatted(count))
                .atMost(TIMEOUT)
                .until(() -> redis.opsForStream().range(properties.key(), Range.unbounded()), records -> records.size() >= count);
    }

    private static Stream<Arguments> topics() {
        return Stream.of(
                row(TopicNames.ORDER_CREATED, FeedKafkaEvents::orderCreated, "ORDER_CREATED"),
                row(TopicNames.PAYMENT_CAPTURED, FeedKafkaEvents::paymentCaptured, "PAYMENT_CAPTURED"),
                row(TopicNames.ORDER_COMPLETED, FeedKafkaEvents::orderCompleted, "ORDER_COMPLETED"),
                row(TopicNames.ORDER_CANCELLED, FeedKafkaEvents::orderCancelled, "ORDER_CANCELLED"));
    }

    private static Arguments row(final String topic, final BiFunction<UUID, UUID, OrderflowEvent<?>> event, final String type) {
        return Arguments.of(Named.of(topic, event), topic, type);
    }
}
