package com.deveyk.orderflow.order.adapter.in.messaging;

import ch.qos.logback.classic.Level;
import com.deveyk.orderflow.order.application.order.port.OrderReadPort;
import com.deveyk.orderflow.order.application.order.port.OrderSavePort;
import com.deveyk.orderflow.order.domain.order.model.CancellationReason;
import com.deveyk.orderflow.order.domain.order.model.Order;
import com.deveyk.orderflow.order.domain.order.model.OrderId;
import com.deveyk.orderflow.order.domain.order.model.OrderStatus;
import com.deveyk.orderflow.order.testsupport.OrderTestContainerConfiguration;
import com.deveyk.orderflow.order.testsupport.OrderValidTestData;
import com.deveyk.orderflow.order.testsupport.builder.OrderBuilder;
import com.deveyk.orderflow.order.testsupport.builder.OrderCompleteRequestedEventBuilder;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCompleteRequestedPayload;
import com.deveyk.orderflow.shared.testsupport.messaging.InboxAssert;
import com.deveyk.orderflow.shared.testsupport.messaging.MessageProbe;
import com.deveyk.orderflow.shared.testsupport.messaging.OutboxAssert;
import com.jayway.jsonpath.JsonPath;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.support.KafkaHeaders;

import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class OrderCompleteRequestedKafkaListenerIT extends OrderTestContainerConfiguration {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final String CORRELATION_ID = "black-friday-checkout-1";

    @Autowired
    private OrderReadPort orderReadPort;

    @Autowired
    private OrderSavePort orderSavePort;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("PENDING sipariş COMPLETED olur; order.completed komutun correlationId'siyle outbox'a yazılır, mesaj inbox'a kaydedilir")
    void givenPendingOrder_whenCompleteRequested_thenCompletedAndReplied() {
        // Given
        final Order order = stored(new OrderBuilder().withValidValues().build());
        final OrderflowEvent<OrderCompleteRequestedPayload> event = new OrderCompleteRequestedEventBuilder().withValidValues()
                .withOrderId(order.getId().value())
                .withCorrelationId(CORRELATION_ID)
                .build();

        // When
        messagePublisher.publishEvent(TopicNames.ORDER_COMPLETE_REQUESTED, event);

        // Then
        awaitStatus(order.getId(), OrderStatus.COMPLETED);

        final OutboxAssert.OutboxRow reply = OutboxAssert.of(jdbcTemplate).hasEvent(order.getId().value().toString(),
                EventDefinitions.ORDER_COMPLETED.eventType());
        assertThat(reply.topic()).isEqualTo(TopicNames.ORDER_COMPLETED);
        assertThat(JsonPath.<String>read(reply.payload(), "$.payload.customerId")).isEqualTo(OrderValidTestData.Customer.ID.toString());
        // Korelasyon zinciri (08 §14): inbox komutun correlationId'sini MDC'ye koyar, EventBuilder cevaba yazar.
        assertThat(JsonPath.<String>read(reply.payload(), "$.metadata.correlationId")).isEqualTo(CORRELATION_ID);

        InboxAssert.of(jdbcTemplate).processedOnce(OrderCompleteRequestedKafkaListener.CONSUMER, event.metadata().eventId());
    }

    @Test
    @DisplayName("Zaten COMPLETED sipariş değişmez; yeniden gönderilen komut order.completed'ı yeniden yazar (checkout-saga.md §5)")
    void givenCompletedOrder_whenCompleteRequestedAgain_thenReplyPublishedAgain() {
        // Given
        final Order order = stored(new OrderBuilder().withValidValues().withStatus(OrderStatus.COMPLETED).build());
        final OrderflowEvent<OrderCompleteRequestedPayload> event = new OrderCompleteRequestedEventBuilder().withValidValues()
                .withOrderId(order.getId().value())
                .build();

        // When
        messagePublisher.publishEvent(TopicNames.ORDER_COMPLETE_REQUESTED, event);

        // Then
        awaitProcessed(event.metadata().eventId());
        OutboxAssert.of(jdbcTemplate).hasEvent(order.getId().value().toString(), EventDefinitions.ORDER_COMPLETED.eventType());

        final Order unchanged = orderReadPort.findById(order.getId()).orElseThrow();
        assertThat(unchanged.getVersion()).isZero();
        assertThat(unchanged.getLastModifiedAt()).isEqualTo(OrderValidTestData.NOW);
        assertThat(logTracker.findMessage(Level.INFO, "Order completion repeated, reply published again orderId="
                + order.getId().value())).isPresent();
    }

    @Test
    @DisplayName("CANCELLED sipariş tamamlanamaz: retry'sız DLT'ye gider, inbox ve outbox kaydı yazılmaz")
    void givenCancelledOrder_whenCompleteRequested_thenDeadLettered() {
        // Given
        final Order order = stored(new OrderBuilder().withValidValues()
                .withStatus(OrderStatus.CANCELLED)
                .withCancellationReason(CancellationReason.SAGA_TIMEOUT)
                .build());
        final String orderId = order.getId().value().toString();
        final OrderflowEvent<OrderCompleteRequestedPayload> event = new OrderCompleteRequestedEventBuilder().withValidValues()
                .withOrderId(order.getId().value())
                .build();
        final String deadLetterTopic = TopicNames.deadLetter(TopicNames.ORDER_COMPLETE_REQUESTED, "order-service");

        try (MessageProbe probe = MessageProbe.on(KAFKA.getBootstrapServers(), deadLetterTopic)) {

            // When
            messagePublisher.publishEvent(TopicNames.ORDER_COMPLETE_REQUESTED, event);

            // Then
            final ConsumerRecord<String, String> deadLetter = probe.awaitMessage(orderId);
            assertThat(MessageProbe.header(deadLetter, KafkaHeaders.DLT_EXCEPTION_CAUSE_FQCN))
                    .isEqualTo("com.deveyk.orderflow.order.domain.order.exception.InvalidOrderStateException");

            InboxAssert.of(jdbcTemplate).notProcessed(OrderCompleteRequestedKafkaListener.CONSUMER, event.metadata().eventId());
            OutboxAssert.of(jdbcTemplate).hasNoEvent(orderId);
            assertThat(orderReadPort.findById(order.getId()).orElseThrow().getStatus()).isEqualTo(OrderStatus.CANCELLED);
        }
    }

    private Order stored(final Order order) {
        orderSavePort.create(order);
        return order;
    }

    private void awaitStatus(final OrderId orderId, final OrderStatus status) {
        Awaitility.await("order %s %s".formatted(orderId.value(), status))
                .atMost(TIMEOUT)
                .until(() -> orderReadPort.findById(orderId), found -> found.filter(o -> o.getStatus() == status).isPresent());
    }

    private void awaitProcessed(final UUID eventId) {
        Awaitility.await("inbox row for event %s".formatted(eventId))
                .atMost(TIMEOUT)
                .untilAsserted(() -> InboxAssert.of(jdbcTemplate).processedOnce(OrderCompleteRequestedKafkaListener.CONSUMER, eventId));
    }
}
