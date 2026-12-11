package com.deveyk.orderflow.notification.adapter.in.messaging;

import ch.qos.logback.classic.Level;
import com.deveyk.orderflow.notification.application.notification.port.NotificationReadPort;
import com.deveyk.orderflow.notification.domain.notification.model.CancelRejectionReason;
import com.deveyk.orderflow.notification.domain.notification.model.Notification;
import com.deveyk.orderflow.notification.domain.notification.model.NotificationType;
import com.deveyk.orderflow.notification.domain.notification.model.OrderId;
import com.deveyk.orderflow.notification.testsupport.NotificationTestContainerConfiguration;
import com.deveyk.orderflow.notification.testsupport.NotificationValidTestData;
import com.deveyk.orderflow.notification.testsupport.builder.CheckoutCancelRejectedEventBuilder;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.checkout.CheckoutCancelRejectedPayload;
import com.deveyk.orderflow.shared.testsupport.messaging.InboxAssert;
import com.deveyk.orderflow.shared.testsupport.messaging.MessageProbe;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.support.KafkaHeaders;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class CheckoutCancelRejectedKafkaListenerIT extends NotificationTestContainerConfiguration {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final String DEAD_LETTER_TOPIC = TopicNames.deadLetter(TopicNames.CHECKOUT_CANCEL_REJECTED, "notification-service");

    @Autowired
    private NotificationReadPort notificationReadPort;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("checkout.cancel.rejected bildirimi ret sebebiyle kaydeder ve log kanalıyla gönderir; inbox'a işlendi yazılır")
    void givenCancelRejected_whenConsumed_thenNotificationRecordedWithRejectionReason() {
        // Given
        final OrderflowEvent<CheckoutCancelRejectedPayload> event = new CheckoutCancelRejectedEventBuilder()
                .withValidValues()
                .build();

        final OrderId orderId = new OrderId(event.payload().orderId());

        // When
        messagePublisher.publishEvent(TopicNames.CHECKOUT_CANCEL_REJECTED, event);

        // Then
        final Notification notification = Awaitility.await("notification of order %s".formatted(orderId.value()))
                .atMost(TIMEOUT)
                .until(() -> notificationReadPort.findByOrderIdAndType(orderId, NotificationType.CANCEL_REJECTED), found -> found.isPresent())
                .orElseThrow();

        assertThat(notification.getCustomerId()).isEqualTo(NotificationValidTestData.Customer.CUSTOMER_ID);
        assertThat(notification.getRejectionReason()).contains(CancelRejectionReason.ALREADY_CAPTURED);

        assertThat(logTracker.findMessage(Level.INFO, "text=\"Your cancellation request was rejected: ALREADY_CAPTURED.\"")).isPresent();
        InboxAssert.of(jdbcTemplate).processedOnce(CheckoutCancelRejectedKafkaListener.CONSUMER, event.metadata().eventId());
    }

    @Test
    @DisplayName("Bilinmeyen ret sebebi retry'sız DLT'ye gider; bildirim ve inbox kaydı yazılmaz")
    void givenUnknownReason_whenConsumed_thenDeadLettered() {
        // Given
        final OrderflowEvent<CheckoutCancelRejectedPayload> event = new CheckoutCancelRejectedEventBuilder()
                .withValidValues()
                .withReason("TOO_LATE")
                .build();

        final String orderId = event.payload().orderId().toString();

        // When / Then
        try (MessageProbe probe = MessageProbe.on(KAFKA.getBootstrapServers(), DEAD_LETTER_TOPIC)) {
            messagePublisher.publishEvent(TopicNames.CHECKOUT_CANCEL_REJECTED, event);

            final ConsumerRecord<String, String> deadLetter = probe.awaitMessage(orderId);
            assertThat(MessageProbe.header(deadLetter, KafkaHeaders.DLT_EXCEPTION_CAUSE_FQCN))
                    .isEqualTo("com.deveyk.orderflow.shared.messaging.exception.InvalidEventException");
        }

        InboxAssert.of(jdbcTemplate).notProcessed(CheckoutCancelRejectedKafkaListener.CONSUMER, event.metadata().eventId());
        assertThat(notificationReadPort.findByOrderIdAndType(new OrderId(event.payload().orderId()), NotificationType.CANCEL_REJECTED)).isEmpty();
    }
}
