package com.deveyk.orderflow.orchestrator.adapter.out.persistence.checkout;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

interface CheckoutSagaRepository extends JpaRepository<CheckoutSagaEntity, UUID> {
}
