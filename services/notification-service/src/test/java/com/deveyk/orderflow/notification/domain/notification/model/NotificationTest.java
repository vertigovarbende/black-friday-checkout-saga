package com.deveyk.orderflow.notification.domain.notification.model;

import com.deveyk.orderflow.notification.domain.notification.exception.NotificationErrorCode;
import com.deveyk.orderflow.notification.testsupport.NotificationValidTestData;
import com.deveyk.orderflow.notification.testsupport.builder.NotificationBuilder;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.deveyk.orderflow.notification.testsupport.NotificationValidTestData.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NotificationTest {

    private static final OrderId ORDER_ID = NotificationValidTestData.Order.ORDER_ID;
    private static final CustomerId CUSTOMER_ID = NotificationValidTestData.Customer.CUSTOMER_ID;

    @Test
    @DisplayName("Tamamlanma bildirimi siparişin ve müşterinin kimliğiyle, sebepsiz oluşur; kimliği yenidir")
    void givenCompletedOrder_whenOrderCompleted_thenNotificationWithoutReason() {
        // When
        final Notification notification = Notification.orderCompleted(ORDER_ID, CUSTOMER_ID, NOW);

        // Then
        assertThat(notification.getId()).isNotNull();
        assertThat(notification.getOrderId()).isEqualTo(ORDER_ID);
        assertThat(notification.getCustomerId()).isEqualTo(CUSTOMER_ID);
        assertThat(notification.getType()).isEqualTo(NotificationType.ORDER_COMPLETED);
        assertThat(notification.getCancellationReason()).isEmpty();
        assertThat(notification.getRejectionReason()).isEmpty();
        assertThat(notification.getNotifiedAt()).isEqualTo(NOW);
        assertThat(notification.getVersion()).isZero();
    }

    @Test
    @DisplayName("İptal bildirimi sebebiyle oluşur")
    void givenCancelledOrder_whenOrderCancelled_thenNotificationWithReason() {
        // When
        final Notification notification = Notification.orderCancelled(ORDER_ID, CUSTOMER_ID, CancellationReason.PAYMENT_DECLINED, NOW);

        // Then
        assertThat(notification.getType()).isEqualTo(NotificationType.ORDER_CANCELLED);
        assertThat(notification.getCancellationReason()).contains(CancellationReason.PAYMENT_DECLINED);
    }

    @Test
    @DisplayName("İptal reddi bildirimi ret sebebiyle oluşur; iptal sebebi taşımaz")
    void givenRejectedCancelRequest_whenCancelRejected_thenNotificationWithRejectionReason() {
        // When
        final Notification notification = Notification.cancelRejected(ORDER_ID, CUSTOMER_ID, CancelRejectionReason.ALREADY_CAPTURED, NOW);

        // Then
        assertThat(notification.getType()).isEqualTo(NotificationType.CANCEL_REJECTED);
        assertThat(notification.getRejectionReason()).contains(CancelRejectionReason.ALREADY_CAPTURED);
        assertThat(notification.getCancellationReason()).isEmpty();
    }

    @Test
    @DisplayName("Ret sebepsiz iptal reddi bildirimi NTF_008, ret sebepli başka tip NTF_009")
    void givenRejectionReasonMismatch_whenCreate_thenRejected() {
        // When / Then
        assertRejected(() -> Notification.cancelRejected(ORDER_ID, CUSTOMER_ID, null, NOW),
                NotificationErrorCode.REJECTION_REASON_REQUIRED);
        assertRejected(() -> new NotificationBuilder().withValidValues().withRejectionReason(CancelRejectionReason.ALREADY_COMPLETED).build(),
                NotificationErrorCode.REJECTION_REASON_NOT_ALLOWED);
        assertRejected(() -> new NotificationBuilder().withValidValues().withCancellation(CancellationReason.SAGA_TIMEOUT)
                        .withRejectionReason(CancelRejectionReason.ALREADY_CAPTURED).build(),
                NotificationErrorCode.REJECTION_REASON_NOT_ALLOWED);
    }

    @Test
    @DisplayName("Sebepsiz iptal bildirimi NTF_005, sebepli tamamlanma bildirimi NTF_006")
    void givenReasonMismatch_whenCreate_thenRejected() {
        // When / Then
        assertRejected(() -> Notification.orderCancelled(ORDER_ID, CUSTOMER_ID, null, NOW),
                NotificationErrorCode.CANCELLATION_REASON_REQUIRED);
        assertRejected(() -> new NotificationBuilder().withValidValues().withCancellationReason(CancellationReason.SAGA_TIMEOUT).build(),
                NotificationErrorCode.CANCELLATION_REASON_NOT_ALLOWED);
    }

    @Test
    @DisplayName("Kimlik, sipariş, müşteri, tip ve zaman zorunludur")
    void givenMissingField_whenRehydrate_thenRejected() {
        // When / Then
        assertRejected(() -> new NotificationBuilder().withValidValues().withId(null).build(), NotificationErrorCode.NOTIFICATION_ID_REQUIRED);
        assertRejected(() -> new NotificationBuilder().withValidValues().withOrderId(null).build(), NotificationErrorCode.ORDER_REQUIRED);
        assertRejected(() -> new NotificationBuilder().withValidValues().withCustomerId(null).build(), NotificationErrorCode.CUSTOMER_REQUIRED);
        assertRejected(() -> new NotificationBuilder().withValidValues().withType(null).build(), NotificationErrorCode.NOTIFICATION_TYPE_REQUIRED);
        assertRejected(() -> new NotificationBuilder().withValidValues().withNotifiedAt(null).build(), NotificationErrorCode.TIMESTAMP_REQUIRED);
    }

    private static void assertRejected(final ThrowingCallable creation, final NotificationErrorCode errorCode) {
        assertThatThrownBy(creation)
                .isInstanceOfSatisfying(DomainValidationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(errorCode));
    }
}
