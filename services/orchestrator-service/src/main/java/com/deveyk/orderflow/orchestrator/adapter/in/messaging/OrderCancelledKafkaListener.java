package com.deveyk.orderflow.orchestrator.adapter.in.messaging;

import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyOrderCancelledUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import com.deveyk.orderflow.shared.inbox.port.InboxMessage;
import com.deveyk.orderflow.shared.inbox.support.InboxProcessor;
import com.deveyk.orderflow.shared.messaging.EventJsonReader;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCancelledPayload;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

// C1'in cevabı: CANCELLED.
// Geçilmiş adımın ya da telafide gelen ileri adımın cevabı yok sayılır (§5); saga yoksa not-found → kısa retry → DLT.
@Component
@RequiredArgsConstructor
class OrderCancelledKafkaListener {

    static final String CONSUMER = "orchestrator-service.order-cancelled";

    private final EventJsonReader eventJsonReader;
    private final InboxProcessor inboxProcessor;
    private final UseCaseHandler<CheckoutSaga, ApplyOrderCancelledUseCase> applyOrderCancelledUseCaseHandler;

    @KafkaListener(id = "order-cancelled", idIsGroup = false, topics = TopicNames.ORDER_CANCELLED)
    public void onMessage(final String message) {

        final OrderflowEvent<OrderCancelledPayload> event = eventJsonReader.read(message, OrderCancelledPayload.class);
        final ApplyOrderCancelledUseCase useCase = OrderCancelledPayloadToUseCaseMapper.toUseCase(event);
        inboxProcessor.process(InboxMessage.of(CONSUMER, event.metadata()), () -> applyOrderCancelledUseCaseHandler.handle(useCase));

    }
}
