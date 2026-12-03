package com.deveyk.orderflow.orchestrator.adapter.out.persistence.checkout;

import com.deveyk.orderflow.orchestrator.domain.checkout.model.CancellationReason;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSagaStep;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaStatus;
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

// Saga'nın durumu. Adım geçmişi ayrı tabloda (CheckoutSagaStepEntity); aralarında JPA ilişkisi yok.
@Getter
@Entity
@Table(name = "checkout_sagas")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class CheckoutSagaEntity extends BaseEntity {

    // orderId
    @Id
    private UUID id;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Column(name = "total_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal totalAmount;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private SagaStatus status;

    // Son durumlarda null.
    @Enumerated(EnumType.STRING)
    @Column(name = "current_step", length = 30)
    private CheckoutSagaStep currentStep;

    @Enumerated(EnumType.STRING)
    @Column(name = "cancellation_reason", length = 30)
    private CancellationReason cancellationReason;

    // Son durumlarda ve takılmış saga'da null.
    @Column(name = "step_deadline")
    private Instant stepDeadline;

    @Column(name = "step_attempts", nullable = false)
    private int stepAttempts;

    @Column(name = "cancel_requested", nullable = false)
    private boolean cancelRequested;

    // Domain'de yok: order.created'ın korelasyonu, oluştururken MDC'den alınır.
    @Column(name = "correlation_id", length = 128, updatable = false)
    private String correlationId;

    // Domain'in startedAt'i (iş zamanı); BaseEntity'nin created_at'i teknik zamandır.
    @Column(name = "started_at", nullable = false, updatable = false)
    private Instant startedAt;

    @Column(name = "last_modified_at", nullable = false)
    private Instant lastModifiedAt;

    @Builder
    private CheckoutSagaEntity(final UUID id,
                               final UUID customerId,
                               final BigDecimal totalAmount,
                               final String currency,
                               final SagaStatus status,
                               final CheckoutSagaStep currentStep,
                               final CancellationReason cancellationReason,
                               final Instant stepDeadline,
                               final int stepAttempts,
                               final boolean cancelRequested,
                               final String correlationId,
                               final Instant startedAt,
                               final Instant lastModifiedAt) {
        this.id = id;
        this.customerId = customerId;
        this.totalAmount = totalAmount;
        this.currency = currency;
        this.status = status;
        this.currentStep = currentStep;
        this.cancellationReason = cancellationReason;
        this.stepDeadline = stepDeadline;
        this.stepAttempts = stepAttempts;
        this.cancelRequested = cancelRequested;
        this.correlationId = correlationId;
        this.startedAt = startedAt;
        this.lastModifiedAt = lastModifiedAt;
    }

    // Müşteri, tutar ve başlangıç saga kurulduktan sonra değişmez; sadece durum alanları güncellenir.
    void applyState(final SagaStatus status,
                    final CheckoutSagaStep currentStep,
                    final CancellationReason cancellationReason,
                    final Instant stepDeadline,
                    final int stepAttempts,
                    final boolean cancelRequested,
                    final Instant lastModifiedAt) {
        this.status = status;
        this.currentStep = currentStep;
        this.cancellationReason = cancellationReason;
        this.stepDeadline = stepDeadline;
        this.stepAttempts = stepAttempts;
        this.cancelRequested = cancelRequested;
        this.lastModifiedAt = lastModifiedAt;
    }
}
