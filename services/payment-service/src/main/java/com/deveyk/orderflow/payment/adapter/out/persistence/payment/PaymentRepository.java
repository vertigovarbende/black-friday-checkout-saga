package com.deveyk.orderflow.payment.adapter.out.persistence.payment;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

interface PaymentRepository extends JpaRepository<PaymentEntity, UUID> {

}
