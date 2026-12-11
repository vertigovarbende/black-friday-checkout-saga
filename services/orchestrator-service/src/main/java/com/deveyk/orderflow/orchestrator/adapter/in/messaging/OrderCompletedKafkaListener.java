package com.deveyk.orderflow.orchestrator.adapter.in.messaging;

import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyOrderCompletedUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import com.deveyk.orderflow.shared.inbox.port.InboxMessage;
import com.deveyk.orderflow.shared.inbox.support.InboxProcessor;
import com.deveyk.orderflow.shared.messaging.EventJsonReader;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCompletedPayload;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

// T5'in cevabı: COMPLETED. product-service de dinler (stok commit); consumer group'lar ayrı.
// Geçilmiş adımın ya da telafide gelen ileri adımın cevabı yok sayılır (§5); saga yoksa not-found → kısa retry → DLT.
@Component
@RequiredArgsConstructor
class OrderCompletedKafkaListener {

    static final String CONSUMER = "orchestrator-service.order-completed";

    private final EventJsonReader eventJsonReader;
    private final InboxProcessor inboxProcessor;
    private final UseCaseHandler<CheckoutSaga, ApplyOrderCompletedUseCase> applyOrderCompletedUseCaseHandler;

    @KafkaListener(id = "order-completed", idIsGroup = false, topics = TopicNames.ORDER_COMPLETED)
    public void onMessage(final String message) {

        final OrderflowEvent<OrderCompletedPayload> event = eventJsonReader.read(message, OrderCompletedPayload.class);
        final ApplyOrderCompletedUseCase useCase = OrderCompletedPayloadToUseCaseMapper.toUseCase(event);
        inboxProcessor.process(InboxMessage.of(CONSUMER, event.metadata()), () -> applyOrderCompletedUseCaseHandler.handle(useCase));

    }
}
