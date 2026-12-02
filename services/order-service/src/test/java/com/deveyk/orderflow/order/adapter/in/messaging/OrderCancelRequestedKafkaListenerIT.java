package com.deveyk.orderflow.order.adapter.in.messaging;

import com.deveyk.orderflow.order.application.order.port.OrderReadPort;
import com.deveyk.orderflow.order.application.order.port.OrderSavePort;
import com.deveyk.orderflow.order.domain.order.model.CancellationReason;
import com.deveyk.orderflow.order.domain.order.model.Order;
import com.deveyk.orderflow.order.domain.order.model.OrderId;
import com.deveyk.orderflow.order.domain.order.model.OrderStatus;
import com.deveyk.orderflow.order.testsupport.OrderTestContainerConfiguration;
import com.deveyk.orderflow.order.testsupport.builder.OrderBuilder;
import com.deveyk.orderflow.order.testsupport.builder.OrderCancelRequestedEventBuilder;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCancelRequestedPayload;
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

import static org.assertj.core.api.Assertions.assertThat;

class OrderCancelRequestedKafkaListenerIT extends OrderTestContainerConfiguration {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final String DEAD_LETTER_TOPIC = TopicNames.deadLetter(TopicNames.ORDER_CANCEL_REQUESTED, "order-service");

    @Autowired
    private OrderReadPort orderReadPort;

    @Autowired
    private OrderSavePort orderSavePort;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("PENDING sipariş komuttaki sebeple CANCELLED olur; order.cancelled aynı sebeple outbox'a yazılır")
    void givenPendingOrder_whenCancelRequested_thenCancelledAndReplied() {
        // Given
        final Order order = stored(new OrderBuilder().withValidValues().build());
        final OrderflowEvent<OrderCancelRequestedPayload> event = new OrderCancelRequestedEventBuilder().withValidValues()
                .withOrderId(order.getId().value())
                .withReason(CancellationReason.PAYMENT_DECLINED.name())
                .build();

        // When
        messagePublisher.publishEvent(TopicNames.ORDER_CANCEL_REQUESTED, event);

        // Then
        final Order cancelled = awaitStatus(order.getId(), OrderStatus.CANCELLED);
        assertThat(cancelled.getCancellationReason()).contains(CancellationReason.PAYMENT_DECLINED);

        final OutboxAssert.OutboxRow reply = OutboxAssert.of(jdbcTemplate).hasEvent(order.getId().value().toString(),
                EventDefinitions.ORDER_CANCELLED.eventType());
        assertThat(reply.topic()).isEqualTo(TopicNames.ORDER_CANCELLED);
        assertThat(JsonPath.<String>read(reply.payload(), "$.payload.reason")).isEqualTo(CancellationReason.PAYMENT_DECLINED.name());

        InboxAssert.of(jdbcTemplate).processedOnce(OrderCancelRequestedKafkaListener.CONSUMER, event.metadata().eventId());
    }

    @Test
    @DisplayName("Bilinmeyen iptal sebebi retry'sız DLT'ye gider; sipariş PENDING kalır, inbox kaydı yazılmaz")
    void givenUnknownReason_whenCancelRequested_thenDeadLettered() {
        // Given
        final Order order = stored(new OrderBuilder().withValidValues().build());
        final OrderflowEvent<OrderCancelRequestedPayload> event = new OrderCancelRequestedEventBuilder().withValidValues()
                .withOrderId(order.getId().value())
                .withReason("CHANGED_MIND")
                .build();

        // When / Then
        assertDeadLettered(order, event, "com.deveyk.orderflow.shared.messaging.exception.InvalidEventException");
        assertThat(orderReadPort.findById(order.getId()).orElseThrow().getStatus()).isEqualTo(OrderStatus.PENDING);
    }

    @Test
    @DisplayName("COMPLETED sipariş iptal edilemez: retry'sız DLT'ye gider, sipariş değişmez")
    void givenCompletedOrder_whenCancelRequested_thenDeadLettered() {
        // Given
        final Order order = stored(new OrderBuilder().withValidValues().withStatus(OrderStatus.COMPLETED).build());
        final OrderflowEvent<OrderCancelRequestedPayload> event = new OrderCancelRequestedEventBuilder().withValidValues()
                .withOrderId(order.getId().value())
                .build();

        // When / Then
        assertDeadLettered(order, event, "com.deveyk.orderflow.order.domain.order.exception.InvalidOrderStateException");
        assertThat(orderReadPort.findById(order.getId()).orElseThrow().getStatus()).isEqualTo(OrderStatus.COMPLETED);
    }

    private void assertDeadLettered(final Order order, final OrderflowEvent<OrderCancelRequestedPayload> event, final String causeClassName) {
        final String orderId = order.getId().value().toString();

        try (MessageProbe probe = MessageProbe.on(KAFKA.getBootstrapServers(), DEAD_LETTER_TOPIC)) {
            messagePublisher.publishEvent(TopicNames.ORDER_CANCEL_REQUESTED, event);

            final ConsumerRecord<String, String> deadLetter = probe.awaitMessage(orderId);
            assertThat(MessageProbe.header(deadLetter, KafkaHeaders.DLT_EXCEPTION_CAUSE_FQCN)).isEqualTo(causeClassName);
        }

        InboxAssert.of(jdbcTemplate).notProcessed(OrderCancelRequestedKafkaListener.CONSUMER, event.metadata().eventId());
        OutboxAssert.of(jdbcTemplate).hasNoEvent(orderId);
    }

    private Order stored(final Order order) {
        orderSavePort.create(order);
        return order;
    }

    private Order awaitStatus(final OrderId orderId, final OrderStatus status) {
        return Awaitility.await("order %s %s".formatted(orderId.value(), status))
                .atMost(TIMEOUT)
                .until(() -> orderReadPort.findById(orderId), found -> found.filter(o -> o.getStatus() == status).isPresent())
                .orElseThrow();
    }
}
