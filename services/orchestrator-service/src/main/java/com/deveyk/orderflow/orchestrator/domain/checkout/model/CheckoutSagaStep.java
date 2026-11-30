package com.deveyk.orderflow.orchestrator.domain.checkout.model;

// Saga'nın adımları (checkout-saga.md §3). T1 order.created'ın kendisidir: komutu yoktur, cevabı beklenmez.
public enum CheckoutSagaStep {

    T1(SagaDirection.FORWARD),        // order.created
    T2(SagaDirection.FORWARD),        // stock.reserve.requested
    T3(SagaDirection.FORWARD),        // payment.authorize.requested
    T4(SagaDirection.FORWARD),        // payment.capture.requested — dönüşü olmayan nokta
    T5(SagaDirection.FORWARD),        // order.complete.requested
    C1(SagaDirection.COMPENSATION),   // order.cancel.requested
    C2(SagaDirection.COMPENSATION),   // stock.release.requested
    C3(SagaDirection.COMPENSATION);   // payment.void.requested

    private final SagaDirection direction;

    CheckoutSagaStep(final SagaDirection direction) {
        this.direction = direction;
    }

    public SagaDirection direction() {
        return direction;
    }
}
