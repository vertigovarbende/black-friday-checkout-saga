package com.deveyk.orderflow.order.adapter.out.persistence.order;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

interface OrderRepository extends JpaRepository<OrderEntity, UUID> {

    @EntityGraph(attributePaths = "lines")
    Optional<OrderEntity> findWithLinesById(UUID id);

    @Query("""
            select coalesce(sum(line.quantity), 0)
            from OrderLineEntity line
            where line.productId = :productId and line.order.placedAt >= :since
            """)
    long sumQuantityByProductIdPlacedSince(@Param("productId") UUID productId, @Param("since") Instant since);

}
