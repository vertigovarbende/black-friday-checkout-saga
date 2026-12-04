package com.deveyk.orderflow.notification.adapter.out.persistence.notification;

import com.deveyk.orderflow.notification.domain.notification.model.CancelRejectionReason;
import com.deveyk.orderflow.notification.domain.notification.model.CancellationReason;
import com.deveyk.orderflow.notification.domain.notification.model.NotificationType;
import com.deveyk.orderflow.shared.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

// Bildirim değişmez: sadece eklenir, güncellenmez.
@Getter
@Entity
@Table(name = "notifications")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class NotificationEntity extends BaseEntity {

    @Id
    private UUID id;

    @Column(name = "order_id", nullable = false, updatable = false)
    private UUID orderId;

    @Column(name = "customer_id", nullable = false, updatable = false)
    private UUID customerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, updatable = false, length = 30)
    private NotificationType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "cancellation_reason", updatable = false, length = 30)
    private CancellationReason cancellationReason;

    @Enumerated(EnumType.STRING)
    @Column(name = "rejection_reason", updatable = false, length = 30)
    private CancelRejectionReason rejectionReason;

    // Domain'in notifiedAt'i (iş zamanı); BaseEntity'nin created_at'i teknik zamandır.
    @Column(name = "notified_at", nullable = false, updatable = false)
    private Instant notifiedAt;

    @Builder
    private NotificationEntity(final UUID id,
                               final UUID orderId,
                               final UUID customerId,
                               final NotificationType type,
                               final CancellationReason cancellationReason,
                               final CancelRejectionReason rejectionReason,
                               final Instant notifiedAt) {
        this.id = id;
        this.orderId = orderId;
        this.customerId = customerId;
        this.type = type;
        this.cancellationReason = cancellationReason;
        this.rejectionReason = rejectionReason;
        this.notifiedAt = notifiedAt;
    }
}
