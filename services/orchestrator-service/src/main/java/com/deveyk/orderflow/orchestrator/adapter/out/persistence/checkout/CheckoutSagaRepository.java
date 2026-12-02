package com.deveyk.orderflow.orchestrator.adapter.out.persistence.checkout;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

interface CheckoutSagaRepository extends JpaRepository<CheckoutSagaEntity, UUID> {

    // step_deadline'ın kısmi indeksi (V1): süresi olmayan satırlar indekste yok.
    List<CheckoutSagaEntity> findByStepDeadlineLessThanEqualOrderByStepDeadline(Instant now, Limit limit);
}
