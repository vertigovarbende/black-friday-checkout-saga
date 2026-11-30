package com.deveyk.orderflow.payment.adapter.out.persistence.payment;

import com.deveyk.orderflow.payment.domain.payment.model.DeclineReason;
import com.deveyk.orderflow.payment.domain.payment.model.PaymentStatus;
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

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Getter
@Entity
@Table(name = "payments")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class PaymentEntity extends BaseEntity {

    // orderId
    @Id
    private UUID id;

    // Kapanış kaydında customer_id, amount ve currency null.
    @Column(name = "customer_id")
    private UUID customerId;

    @Column(name = "amount", precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(name = "currency", length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private PaymentStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "decline_reason", length = 30)
    private DeclineReason declineReason;

    // Domain'in createdAt'i (iş zamanı); BaseEntity'nin created_at'i teknik zamandır.
    @Column(name = "requested_at", nullable = false, updatable = false)
    private Instant requestedAt;

    @Column(name = "last_modified_at", nullable = false)
    private Instant lastModifiedAt;

    @Builder
    private PaymentEntity(final UUID id,
                          final UUID customerId,
                          final BigDecimal amount,
                          final String currency,
                          final PaymentStatus status,
                          final DeclineReason declineReason,
                          final Instant requestedAt,
                          final Instant lastModifiedAt) {
        this.id = id;
        this.customerId = customerId;
        this.amount = amount;
        this.currency = currency;
        this.status = status;
        this.declineReason = declineReason;
        this.requestedAt = requestedAt;
        this.lastModifiedAt = lastModifiedAt;
    }

    // Müşteri, tutar ve ret sebebi oluşturulduktan sonra değişmez; sadece durum alanları güncellenir.
    void applyState(final PaymentStatus status, final Instant lastModifiedAt) {
        this.status = status;
        this.lastModifiedAt = lastModifiedAt;
    }
}
