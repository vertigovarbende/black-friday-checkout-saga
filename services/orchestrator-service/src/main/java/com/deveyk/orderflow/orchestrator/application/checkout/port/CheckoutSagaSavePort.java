package com.deveyk.orderflow.orchestrator.application.checkout.port;

import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;

public interface CheckoutSagaSavePort {

    // CheckoutSaga.start ile yeni kurulmuş saga.
    void create(CheckoutSaga saga);

    // Daha önce okunmuş ve değiştirilmiş saga; geçmişin sadece yeni kayıtları eklenir. Okunduğu sürüm artık güncel
    // değilse OptimisticLockingFailureException; çağıran bir transaction içinde olmalıdır.
    void update(CheckoutSaga saga);
}
