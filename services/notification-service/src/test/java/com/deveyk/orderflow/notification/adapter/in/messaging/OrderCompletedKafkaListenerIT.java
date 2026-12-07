package com.deveyk.orderflow.notification.adapter.in.messaging;

import ch.qos.logback.classic.Level;
import com.deveyk.orderflow.notification.application.notification.port.NotificationReadPort;
import com.deveyk.orderflow.notification.domain.notification.model.Notification;
import com.deveyk.orderflow.notification.domain.notification.model.NotificationType;
import com.deveyk.orderflow.notification.domain.notification.model.OrderId;
import com.deveyk.orderflow.notification.testsupport.NotificationTestContainerConfiguration;
import com.deveyk.orderflow.notification.testsupport.NotificationValidTestData;
import com.deveyk.orderflow.notification.testsupport.builder.OrderCompletedEventBuilder;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCompletedPayload;
import com.deveyk.orderflow.shared.testsupport.messaging.InboxAssert;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class OrderCompletedKafkaListenerIT extends NotificationTestContainerConfiguration {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    @Autowired
    private NotificationReadPort notificationReadPort;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("order.completed bildirimi kaydeder ve log kanalıyla gönderir; inbox'a işlendi yazılır")
    void givenOrderCompleted_whenConsumed_thenNotificationRecordedAndSent() {
        // Given
        final OrderflowEvent<OrderCompletedPayload> event = new OrderCompletedEventBuilder()
                .withValidValues()
                .build();

        final UUID orderId = event.payload().orderId();

        // When
        messagePublisher.publishEvent(TopicNames.ORDER_COMPLETED, event);

        // Then
        final Notification notification = awaitNotification(new OrderId(orderId));
        assertThat(notification.getCustomerId()).isEqualTo(NotificationValidTestData.Customer.CUSTOMER_ID);
        assertThat(notification.getCancellationReason()).isEmpty();

        assertThat(logTracker.findMessage(Level.INFO, "Notification sent channel=log customerId=" + NotificationValidTestData.Customer.ID
                + " orderId=" + orderId)).isPresent();
        InboxAssert.of(jdbcTemplate).processedOnce(OrderCompletedKafkaListener.CONSUMER, event.metadata().eventId());
    }

    @Test
    @DisplayName("Aynı siparişin yeni eventId'li tekrarı inbox'tan geçer ama ikinci bildirim gönderilmez")
    void givenRepublishedOrderCompleted_whenConsumed_thenNotifiedOnce() {
        // Given
        final OrderflowEvent<OrderCompletedPayload> first = new OrderCompletedEventBuilder()
                .withValidValues()
                .build();

        final UUID orderId = first.payload().orderId();
        final OrderflowEvent<OrderCompletedPayload> republished = new OrderCompletedEventBuilder()
                .withValidValues()
                .withOrderId(orderId)
                .build();

        messagePublisher.publishEvent(TopicNames.ORDER_COMPLETED, first);
        awaitNotification(new OrderId(orderId));

        // When
        messagePublisher.publishEvent(TopicNames.ORDER_COMPLETED, republished);

        // Then
        Awaitility.await("republished order.completed processed").atMost(TIMEOUT).untilAsserted(() ->
                InboxAssert.of(jdbcTemplate).processedOnce(OrderCompletedKafkaListener.CONSUMER, republished.metadata().eventId()));

        InboxAssert.of(jdbcTemplate).processedOnce(OrderCompletedKafkaListener.CONSUMER, first.metadata().eventId());
        assertThat(logTracker.findMessage(Level.INFO, "Notification already sent, skipped orderId=" + orderId)).isPresent();
        assertThat(notificationReadPort.findLatestByCustomerId(NotificationValidTestData.Customer.CUSTOMER_ID, 10)).hasSize(1);
    }

    private Notification awaitNotification(final OrderId orderId) {
        return Awaitility.await("notification of order %s".formatted(orderId.value()))
                .atMost(TIMEOUT)
                .until(() -> notificationReadPort.findByOrderIdAndType(orderId, NotificationType.ORDER_COMPLETED), found -> found.isPresent())
                .orElseThrow();
    }
}
