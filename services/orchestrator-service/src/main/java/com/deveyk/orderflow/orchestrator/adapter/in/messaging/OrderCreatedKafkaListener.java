package com.deveyk.orderflow.orchestrator.adapter.in.messaging;

import com.deveyk.orderflow.orchestrator.application.checkout.usecase.StartCheckoutSagaUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import com.deveyk.orderflow.shared.inbox.port.InboxMessage;
import com.deveyk.orderflow.shared.inbox.support.InboxProcessor;
import com.deveyk.orderflow.shared.messaging.EventJsonReader;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCreatedPayload;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

// Saga T1: saga kurulur, T2'nin komutu (stock.reserve.requested) aynı transaction'da outbox'a yazılır. Aynı sipariş
// için yeni eventId'li order.created (connector'ın yeniden gönderimi) handler'da yok sayılır.
@Component
@RequiredArgsConstructor
class OrderCreatedKafkaListener {

    static final String CONSUMER = "orchestrator-service.order-created";

    private final EventJsonReader eventJsonReader;
    private final InboxProcessor inboxProcessor;
    private final UseCaseHandler<CheckoutSaga, StartCheckoutSagaUseCase> startCheckoutSagaUseCaseHandler;

    @KafkaListener(id = "order-created", idIsGroup = false, topics = TopicNames.ORDER_CREATED)
    public void onMessage(final String message) {

        final OrderflowEvent<OrderCreatedPayload> event = eventJsonReader.read(message, OrderCreatedPayload.class);
        final StartCheckoutSagaUseCase useCase = OrderCreatedPayloadToUseCaseMapper.toUseCase(event);
        inboxProcessor.process(InboxMessage.of(CONSUMER, event.metadata()), () -> startCheckoutSagaUseCaseHandler.handle(useCase));

    }
}
