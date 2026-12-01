package com.deveyk.orderflow.orchestrator.adapter.out.persistence.checkout;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.UUID;

// Geçmiş satırının kimliği: saga + geçmişteki sırası (1'den başlar).
@Embeddable
public record CheckoutSagaStepKey(@Column(name = "saga_id", nullable = false)
                                  UUID sagaId,
                                  @Column(name = "seq", nullable = false)
                                  int seq) implements Serializable {
}
