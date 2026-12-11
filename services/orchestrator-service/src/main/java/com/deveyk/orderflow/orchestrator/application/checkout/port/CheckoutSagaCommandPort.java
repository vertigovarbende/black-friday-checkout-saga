package com.deveyk.orderflow.orchestrator.application.checkout.port;

import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaCommand;

// Saga'nın komutları (event-catalog.md §2). Her gönderim yeni bir eventId ile outbox'a yazılır; timeout'ta aynı komut
// yeniden gönderilir.
public interface CheckoutSagaCommandPort {

    void send(SagaCommand command);
}
