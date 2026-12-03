package com.deveyk.orderflow.orchestrator.domain.checkout.model;

// RUNNING ileri adımlarda, COMPENSATING telafi adımlarında bekler; COMPLETED ve CANCELLED son durumdur, adım beklemez.
public enum SagaStatus {

    RUNNING(SagaDirection.FORWARD),
    COMPENSATING(SagaDirection.COMPENSATION),
    COMPLETED(null),
    CANCELLED(null);

    private final SagaDirection waitsIn;

    SagaStatus(final SagaDirection waitsIn) {
        this.waitsIn = waitsIn;
    }

    public boolean isFinal() {
        return waitsIn == null;
    }

    // Bu durumda beklenebilecek adım: son durumlarda adım yok; T1 ve iptal isteği sadece geçmişte, beklenmez.
    public boolean allows(final CheckoutSagaStep step) {
        if (isFinal()) {
            return step == null;
        }
        return step != null && !step.isRecordOnly() && step.direction() == waitsIn;
    }

    public boolean needsCancellationReason() {
        return this == COMPENSATING || this == CANCELLED;
    }
}
