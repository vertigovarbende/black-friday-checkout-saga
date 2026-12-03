package com.deveyk.orderflow.orchestrator.adapter.in.messaging;

import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyCheckoutCancelRequestedUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import com.deveyk.orderflow.shared.inbox.port.InboxMessage;
import com.deveyk.orderflow.shared.inbox.support.InboxProcessor;
import com.deveyk.orderflow.shared.messaging.EventJsonReader;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.checkout.CheckoutCancelRequestedPayload;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

// Müşterinin iptal isteği (order-service'ten, checkout-saga.md §4): T2 / T3'te kabul, T4 / T5'te ve tamamlanmış
// saga'da ret. Saga yoksa not-found → kısa retry → DLT.
@Component
@RequiredArgsConstructor
class CheckoutCancelRequestedKafkaListener {

    static final String CONSUMER = "orchestrator-service.checkout-cancel-requested";

    private final EventJsonReader eventJsonReader;
    private final InboxProcessor inboxProcessor;
    private final UseCaseHandler<CheckoutSaga, ApplyCheckoutCancelRequestedUseCase> applyCheckoutCancelRequestedUseCaseHandler;

    @KafkaListener(id = "checkout-cancel-requested", idIsGroup = false, topics = TopicNames.CHECKOUT_CANCEL_REQUESTED)
    public void onMessage(final String message) {

        final OrderflowEvent<CheckoutCancelRequestedPayload> event = eventJsonReader.read(message, CheckoutCancelRequestedPayload.class);
        final ApplyCheckoutCancelRequestedUseCase useCase = CheckoutCancelRequestedPayloadToUseCaseMapper.toUseCase(event);
        inboxProcessor.process(InboxMessage.of(CONSUMER, event.metadata()), () -> applyCheckoutCancelRequestedUseCaseHandler.handle(useCase));

    }
}
