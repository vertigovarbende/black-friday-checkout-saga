package com.deveyk.orderflow.orchestrator.application.checkout.model;

import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;

// Süresi geçmiş bir saga: zamanlayıcı onu ApplySagaTimeoutUseCase ile işler. correlationId order.created'ınkidir
// (checkout_sagas.correlation_id); zamanlayıcı onu MDC'ye koyar, gönderilen komut aynı korelasyonla gider. Saga
// korelasyonsuz kurulduysa null.
public record DueCheckoutSaga(OrderId orderId, String correlationId) {
}
