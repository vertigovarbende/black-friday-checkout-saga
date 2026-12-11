package com.deveyk.orderflow.notification.adapter.out.persistence.notification;

import com.deveyk.orderflow.notification.domain.notification.model.CancelRejectionReason;
import com.deveyk.orderflow.notification.domain.notification.model.CancellationReason;
import com.deveyk.orderflow.notification.domain.notification.model.Notification;
import com.deveyk.orderflow.notification.domain.notification.model.NotificationType;
import com.deveyk.orderflow.notification.domain.notification.model.OrderId;
import com.deveyk.orderflow.notification.testsupport.NotificationTestContainerConfiguration;
import com.deveyk.orderflow.notification.testsupport.NotificationValidTestData;
import com.deveyk.orderflow.notification.testsupport.builder.NotificationBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static com.deveyk.orderflow.notification.testsupport.NotificationValidTestData.LATER;
import static com.deveyk.orderflow.notification.testsupport.NotificationValidTestData.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NotificationAdapterIT extends NotificationTestContainerConfiguration {

    @Autowired
    private NotificationAdapter notificationAdapter;

    @Test
    @DisplayName("Tamamlanma bildirimi kaydedilir, sipariş ve tiple okunur")
    void givenCompletedNotification_whenCreate_thenReadBackByOrderAndType() {
        // Given
        final Notification notification = new NotificationBuilder()
                .withValidValues()
                .build();

        // When
        notificationAdapter.create(notification);

        // Then
        final Notification found = notificationAdapter.findByOrderIdAndType(notification.getOrderId(), NotificationType.ORDER_COMPLETED).orElseThrow();
        assertThat(found.getId()).isEqualTo(notification.getId());
        assertThat(found.getCustomerId()).isEqualTo(NotificationValidTestData.Customer.CUSTOMER_ID);
        assertThat(found.getCancellationReason()).isEmpty();
        assertThat(found.getNotifiedAt()).isEqualTo(NOW);
        assertThat(found.getVersion()).isZero();
        assertThat(notificationAdapter.findByOrderIdAndType(notification.getOrderId(), NotificationType.ORDER_CANCELLED)).isEmpty();
    }

    @Test
    @DisplayName("İptal bildirimi sebebiyle okunur")
    void givenCancelledNotification_whenCreate_thenReadBackWithReason() {
        // Given
        final Notification notification = new NotificationBuilder()
                .withValidValues()
                .withCancellation(CancellationReason.SAGA_TIMEOUT)
                .build();

        // When
        notificationAdapter.create(notification);

        // Then
        assertThat(notificationAdapter.findByOrderIdAndType(notification.getOrderId(), NotificationType.ORDER_CANCELLED).orElseThrow()
                .getCancellationReason()).contains(CancellationReason.SAGA_TIMEOUT);
    }

    @Test
    @DisplayName("İptal reddi bildirimi ret sebebiyle okunur; aynı siparişin iptal bildirimiyle çakışmaz")
    void givenCancelRejectedNotification_whenCreate_thenReadBackWithRejectionReason() {
        // Given
        final Notification notification = new NotificationBuilder()
                .withValidValues()
                .withCancelRejection(CancelRejectionReason.ALREADY_CAPTURED)
                .build();

        final Notification cancelled = new NotificationBuilder()
                .withValidValues()
                .withCancellation(CancellationReason.SAGA_TIMEOUT)
                .build();

        notificationAdapter.create(cancelled);

        // When
        notificationAdapter.create(notification);

        // Then
        final Notification found = notificationAdapter.findByOrderIdAndType(notification.getOrderId(), NotificationType.CANCEL_REJECTED).orElseThrow();
        assertThat(found.getRejectionReason()).contains(CancelRejectionReason.ALREADY_CAPTURED);
        assertThat(found.getCancellationReason()).isEmpty();
    }

    @Test
    @DisplayName("Aynı sipariş ve tip için ikinci bildirim yazılamaz (notifications_order_type_uk)")
    void givenExistingNotification_whenCreateSameOrderAndType_thenDataIntegrityViolation() {
        // Given
        final Notification first = new NotificationBuilder()
                .withValidValues()
                .build();

        final Notification sameOrderAndType = new NotificationBuilder()
                .withValidValues()
                .withNotifiedAt(LATER)
                .build();

        notificationAdapter.create(first);

        // When / Then
        assertThatThrownBy(() -> notificationAdapter.create(sameOrderAndType))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("notifications_order_type_uk");
    }

    @Test
    @DisplayName("Müşterinin bildirimleri en yeniden eskiye döner; başka müşterininki gelmez, limit uygulanır")
    void givenNotificationsOfTwoCustomers_whenFindLatest_thenOwnNewestFirstWithinLimit() {
        // Given
        final Notification older = stored(NOW);
        final Notification newer = stored(LATER);

        final Notification otherCustomers = new NotificationBuilder()
                .withValidValues()
                .withOrderId(randomOrderId())
                .withCustomerId(NotificationValidTestData.OtherCustomer.CUSTOMER_ID)
                .build();

        notificationAdapter.create(otherCustomers);

        // When
        final List<Notification> all = notificationAdapter.findLatestByCustomerId(NotificationValidTestData.Customer.CUSTOMER_ID, 10);
        final List<Notification> limited = notificationAdapter.findLatestByCustomerId(NotificationValidTestData.Customer.CUSTOMER_ID, 1);

        // Then
        assertThat(all).extracting(Notification::getId).containsExactly(newer.getId(), older.getId());
        assertThat(limited).extracting(Notification::getId).containsExactly(newer.getId());
    }

    private Notification stored(final Instant notifiedAt) {
        final Notification notification = new NotificationBuilder()
                .withValidValues()
                .withOrderId(randomOrderId())
                .withNotifiedAt(notifiedAt)
                .build();

        notificationAdapter.create(notification);
        return notification;
    }

    private static OrderId randomOrderId() {
        return new OrderId(UUID.randomUUID());
    }
}
