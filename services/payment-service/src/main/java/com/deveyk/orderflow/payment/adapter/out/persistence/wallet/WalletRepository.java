package com.deveyk.orderflow.payment.adapter.out.persistence.wallet;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

interface WalletRepository extends JpaRepository<WalletEntity, UUID> {

}
