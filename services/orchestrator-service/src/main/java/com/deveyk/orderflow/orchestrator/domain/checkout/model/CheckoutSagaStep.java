package com.deveyk.orderflow.orchestrator.domain.checkout.model;

// Saga'nın adımları (checkout-saga.md §3). Adı DB'de saklanır (current_step, geçmişin step'i): değiştirilmez, yeniden
// numaralandırılmaz (§9). Etiket (T1…T5, C1…C3) belgenin numarasıdır, sadece okumak içindir. ORDER_CREATED (T1)
// order.created'ın kendisidir: komutu yoktur, cevabı beklenmez.
public enum CheckoutSagaStep {

    ORDER_CREATED("T1", SagaDirection.FORWARD),         // order.created
    STOCK_RESERVE("T2", SagaDirection.FORWARD),         // stock.reserve.requested
    PAYMENT_AUTHORIZE("T3", SagaDirection.FORWARD),     // payment.authorize.requested
    PAYMENT_CAPTURE("T4", SagaDirection.FORWARD),       // payment.capture.requested — dönüşü olmayan nokta
    ORDER_COMPLETE("T5", SagaDirection.FORWARD),        // order.complete.requested
    ORDER_CANCEL("C1", SagaDirection.COMPENSATION),     // order.cancel.requested
    STOCK_RELEASE("C2", SagaDirection.COMPENSATION),    // stock.release.requested
    PAYMENT_VOID("C3", SagaDirection.COMPENSATION),     // payment.void.requested
    CANCEL_REQUEST("CR", SagaDirection.FORWARD);        // checkout.cancel.requested (§4): sadece geçmişte, beklenmez

    private final String label;
    private final SagaDirection direction;

    CheckoutSagaStep(final String label, final SagaDirection direction) {
        this.label = label;
        this.direction = direction;
    }

    public String label() {
        return label;
    }

    public SagaDirection direction() {
        return direction;
    }

    // Komutu olmayan, sadece geçmişe yazılan kayıtlar: saga bunlarda beklemez.
    public boolean isRecordOnly() {
        return this == ORDER_CREATED || this == CANCEL_REQUEST;
    }
}
