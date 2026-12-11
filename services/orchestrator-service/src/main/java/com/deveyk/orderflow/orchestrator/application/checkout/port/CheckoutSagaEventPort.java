package com.deveyk.orderflow.orchestrator.application.checkout.port;

import com.deveyk.orderflow.orchestrator.domain.checkout.model.CancelRejectionReason;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;

// Saga'nın olayları; komutları CheckoutSagaCommandPort'ta. Müşterinin iptal isteğinin reddi (checkout-saga.md §4):
// notification dinler.
public interface CheckoutSagaEventPort {

    void publishCancelRejected(CheckoutSaga saga, CancelRejectionReason reason);
}
