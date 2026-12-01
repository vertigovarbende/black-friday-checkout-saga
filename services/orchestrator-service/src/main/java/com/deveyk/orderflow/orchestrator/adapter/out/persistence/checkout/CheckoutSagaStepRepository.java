package com.deveyk.orderflow.orchestrator.adapter.out.persistence.checkout;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

interface CheckoutSagaStepRepository extends JpaRepository<CheckoutSagaStepEntity, CheckoutSagaStepKey> {

    @Query("select s from CheckoutSagaStepEntity s where s.id.sagaId = :sagaId order by s.id.seq")
    List<CheckoutSagaStepEntity> findAllBySagaId(@Param("sagaId") UUID sagaId);

    @Query("select count(s) from CheckoutSagaStepEntity s where s.id.sagaId = :sagaId")
    long countBySagaId(@Param("sagaId") UUID sagaId);
}
