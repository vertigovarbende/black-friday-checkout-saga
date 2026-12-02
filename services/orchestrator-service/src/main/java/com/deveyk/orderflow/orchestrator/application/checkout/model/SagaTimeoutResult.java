package com.deveyk.orderflow.orchestrator.application.checkout.model;

import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.TimeoutOutcome;

// ApplySagaTimeoutUseCase'in sonucu. outcome zamanlayıcı için: STUCK'ta orderflow.saga.stuck artar. Saga'nın son
// halinden çıkarılamaz: zaten takılmış bir saga da NOT_DUE döner.
public record SagaTimeoutResult(CheckoutSaga saga, TimeoutOutcome outcome) {
}
