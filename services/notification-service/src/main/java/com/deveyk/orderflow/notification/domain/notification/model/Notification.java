package com.deveyk.orderflow.notification.domain.notification.model;

import com.deveyk.orderflow.notification.domain.notification.exception.NotificationErrorCode;
import com.deveyk.orderflow.shared.domain.AggregateRoot;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.util.Optional;

// Müşteriye gönderilen bir bildirimin kaydı (05 §7). Bir kez oluşur, değişmez. Sipariş ve tip başına bir bildirim:
// order-service cevabı yeni eventId ile yeniden yayınlayabilir (checkout-saga.md §5); tekrar koruması handler'da ve
// notifications tablosunun unique'inde.
@Getter
public class Notification extends AggregateRoot<NotificationId> {

    private final NotificationId id;
    private final OrderId orderId;
    private final CustomerId customerId;
    private final NotificationType type;
    @Getter(AccessLevel.NONE)
    private final CancellationReason cancellationReason;   // sadece ORDER_CANCELLED'da dolu
    @Getter(AccessLevel.NONE)
    private final CancelRejectionReason rejectionReason;   // sadece CANCEL_REJECTED'da dolu
    private final Instant notifiedAt;

    public static Notification orderCompleted(final OrderId orderId, final CustomerId customerId, final Instant now) {
        return new Notification(NotificationId.newId(), orderId, customerId, NotificationType.ORDER_COMPLETED, null, null, now, 0L);
    }

    public static Notification orderCancelled(final OrderId orderId, final CustomerId customerId, final CancellationReason reason, final Instant now) {
        return new Notification(NotificationId.newId(), orderId, customerId, NotificationType.ORDER_CANCELLED, reason, null, now, 0L);
    }

    // Müşterinin iptal isteği reddedildi: capture'dan sonra ya da tamamlanmış siparişe (checkout-saga.md §4).
    public static Notification cancelRejected(final OrderId orderId, final CustomerId customerId, final CancelRejectionReason reason, final Instant now) {
        return new Notification(NotificationId.newId(), orderId, customerId, NotificationType.CANCEL_REJECTED, null, reason, now, 0L);
    }

    @Builder(builderMethodName = "rehydrate", builderClassName = "Rehydrator")
    private Notification(final NotificationId id,
                         final OrderId orderId,
                         final CustomerId customerId,
                         final NotificationType type,
                         final CancellationReason cancellationReason,
                         final CancelRejectionReason rejectionReason,
                         final Instant notifiedAt,
                         final long version) {

        if (id == null) {
            throw new DomainValidationException(NotificationErrorCode.NOTIFICATION_ID_REQUIRED);
        }

        if (orderId == null) {
            throw new DomainValidationException(NotificationErrorCode.ORDER_REQUIRED);
        }

        if (customerId == null) {
            throw new DomainValidationException(NotificationErrorCode.CUSTOMER_REQUIRED);
        }

        if (type == null) {
            throw new DomainValidationException(NotificationErrorCode.NOTIFICATION_TYPE_REQUIRED);
        }

        if (type == NotificationType.ORDER_CANCELLED && cancellationReason == null) {
            throw new DomainValidationException(NotificationErrorCode.CANCELLATION_REASON_REQUIRED);
        }

        if (type != NotificationType.ORDER_CANCELLED && cancellationReason != null) {
            throw new DomainValidationException(NotificationErrorCode.CANCELLATION_REASON_NOT_ALLOWED, type.name());
        }

        if (type == NotificationType.CANCEL_REJECTED && rejectionReason == null) {
            throw new DomainValidationException(NotificationErrorCode.REJECTION_REASON_REQUIRED);
        }

        if (type != NotificationType.CANCEL_REJECTED && rejectionReason != null) {
            throw new DomainValidationException(NotificationErrorCode.REJECTION_REASON_NOT_ALLOWED, type.name());
        }

        if (notifiedAt == null) {
            throw new DomainValidationException(NotificationErrorCode.TIMESTAMP_REQUIRED);
        }

        this.id = id;
        this.orderId = orderId;
        this.customerId = customerId;
        this.type = type;
        this.cancellationReason = cancellationReason;
        this.rejectionReason = rejectionReason;
        this.notifiedAt = notifiedAt;
        restoreVersion(version);
    }

    public Optional<CancellationReason> getCancellationReason() {
        return Optional.ofNullable(cancellationReason);
    }

    public Optional<CancelRejectionReason> getRejectionReason() {
        return Optional.ofNullable(rejectionReason);
    }
}
