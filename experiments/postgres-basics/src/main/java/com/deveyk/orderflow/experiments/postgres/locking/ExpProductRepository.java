package com.deveyk.orderflow.experiments.postgres.locking;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface ExpProductRepository extends JpaRepository<ExpProduct, UUID> {

    // SELECT … FOR UPDATE: satır transaction bitene kadar kilitli, sıradaki bekler.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from ExpProduct p where p.id = :id")
    Optional<ExpProduct> findForUpdate(@Param("id") UUID id);
}
