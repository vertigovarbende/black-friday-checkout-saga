package com.deveyk.orderflow.experiments.postgres.locking;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.util.UUID;

// optimistic ve pessimistic yöntemlerin entity'si; @Version product-service'teki BaseEntity'nin karşılığı.
@Entity
@Table(name = "products")
public class ExpProduct {

    @Id
    private UUID id;

    @Column(name = "on_hand")
    private int onHand;

    private int reserved;

    @Version
    private long version;

    protected ExpProduct() {
    }

    int available() {
        return onHand - reserved;
    }

    void reserve(final int quantity) {
        reserved += quantity;
    }
}
