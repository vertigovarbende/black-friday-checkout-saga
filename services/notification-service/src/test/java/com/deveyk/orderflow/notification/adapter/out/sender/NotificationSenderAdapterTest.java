package com.deveyk.orderflow.notification.adapter.out.sender;

import ch.qos.logback.classic.Level;
import com.deveyk.orderflow.notification.domain.notification.model.CancelRejectionReason;
import com.deveyk.orderflow.notification.domain.notification.model.CancellationReason;
import com.deveyk.orderflow.notification.domain.notification.model.Notification;
import com.deveyk.orderflow.notification.testsupport.NotificationValidTestData;
import com.deveyk.orderflow.notification.testsupport.builder.NotificationBuilder;
import com.deveyk.orderflow.shared.testsupport.OrderflowUnitTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class NotificationSenderAdapterTest extends OrderflowUnitTest {

    private final NotificationSenderAdapter adapter = new NotificationSenderAdapter();

    @Test
    @DisplayName("Tamamlanma bildirimi log kanalına müşteri, sipariş ve metinle yazılır")
    void givenCompletedNotification_whenSend_thenLoggedWithText() {
        // Given
        final Notification notification = new NotificationBuilder()
                .withValidValues()
                .build();

        // When
        adapter.send(notification);

        // Then
        assertThat(logTracker.findMessage(Level.INFO, "Notification sent channel=log customerId=" + NotificationValidTestData.Customer.ID
                + " orderId=" + NotificationValidTestData.Order.ID + " text=\"Your order has been completed.\"")).isPresent();
    }

    @Test
    @DisplayName("İptal bildiriminin metninde sebep vardır")
    void givenCancelledNotification_whenSend_thenLoggedWithReason() {
        // Given
        final Notification notification = new NotificationBuilder()
                .withValidValues()
                .withCancellation(CancellationReason.PAYMENT_DECLINED)
                .build();

        // When
        adapter.send(notification);

        // Then
        assertThat(logTracker.findMessage(Level.INFO, "text=\"Your order has been cancelled: PAYMENT_DECLINED.\"")).isPresent();
    }

    @Test
    @DisplayName("İptal reddi bildiriminin metninde ret sebebi vardır")
    void givenCancelRejectedNotification_whenSend_thenLoggedWithRejectionReason() {
        // Given
        final Notification notification = new NotificationBuilder()
                .withValidValues()
                .withCancelRejection(CancelRejectionReason.ALREADY_CAPTURED)
                .build();

        // When
        adapter.send(notification);

        // Then
        assertThat(logTracker.findMessage(Level.INFO, "text=\"Your cancellation request was rejected: ALREADY_CAPTURED.\"")).isPresent();
    }
}
