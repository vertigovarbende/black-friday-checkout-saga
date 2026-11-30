package com.deveyk.orderflow.payment.application.payment.port;

import com.deveyk.orderflow.payment.domain.payment.model.Payment;

public interface PaymentSavePort {

    // Payment.request ya da closed ile yeni oluşturulmuş ödeme.
    void create(Payment payment);

    // Daha önce okunmuş ve değiştirilmiş ödeme. Okunduğu sürüm artık güncel değilse OptimisticLockingFailureException;
    // çağıran bir transaction içinde olmalıdır.
    void update(Payment payment);
}
