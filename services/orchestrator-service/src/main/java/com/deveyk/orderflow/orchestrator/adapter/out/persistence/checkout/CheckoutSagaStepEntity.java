package com.deveyk.orderflow.orchestrator.adapter.out.persistence.checkout;

import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSagaStep;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaStepStatus;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;
import org.springframework.data.domain.Persistable;

import java.time.Instant;
import java.util.UUID;

// Adım geçmişinin bir satırı (08 §11): sadece eklenir. @Immutable: Hibernate bu satırları hiç güncellemez.
@Getter
@Entity
@Immutable
@Table(name = "checkout_saga_steps")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class CheckoutSagaStepEntity implements Persistable<CheckoutSagaStepKey> {

    @EmbeddedId
    private CheckoutSagaStepKey id;

    @Enumerated(EnumType.STRING)
    @Column(name = "step", nullable = false, length = 30)
    private CheckoutSagaStep step;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private SagaStepStatus status;

    @Column(name = "message_id")
    private UUID messageId;

    @Column(name = "failure_code", length = 50)
    private String failureCode;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    // Kimlik bizden geldiği için Spring Data satırın yeni olduğunu anlayamaz; save() önce SELECT'lerdi (merge).
    // Yeni satır doğrudan INSERT edilir; DB'den okunan ya da yazılan satır artık yeni değildir.
    @Transient
    @Getter(AccessLevel.NONE)
    private boolean persisted;

    @Builder
    private CheckoutSagaStepEntity(final CheckoutSagaStepKey id,
                                   final CheckoutSagaStep step,
                                   final SagaStepStatus status,
                                   final UUID messageId,
                                   final String failureCode,
                                   final Instant occurredAt) {
        this.id = id;
        this.step = step;
        this.status = status;
        this.messageId = messageId;
        this.failureCode = failureCode;
        this.occurredAt = occurredAt;
    }

    @Override
    public boolean isNew() {
        return !persisted;
    }

    @PostLoad
    @PostPersist
    void markPersisted() {
        this.persisted = true;
    }
}
