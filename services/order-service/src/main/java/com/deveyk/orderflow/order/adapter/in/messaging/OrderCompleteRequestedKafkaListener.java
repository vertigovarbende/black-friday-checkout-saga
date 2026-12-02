package com.deveyk.orderflow.order.adapter.in.messaging;

import com.deveyk.orderflow.order.application.order.usecase.CompleteOrderUseCase;
import com.deveyk.orderflow.order.domain.order.model.Order;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import com.deveyk.orderflow.shared.inbox.port.InboxMessage;
import com.deveyk.orderflow.shared.inbox.support.InboxProcessor;
import com.deveyk.orderflow.shared.messaging.EventJsonReader;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCompleteRequestedPayload;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class OrderCompleteRequestedKafkaListener {

    static final String CONSUMER = "order-service.order-complete-requested";

    private final EventJsonReader eventJsonReader;
    private final InboxProcessor inboxProcessor;
    private final UseCaseHandler<Order, CompleteOrderUseCase> completeOrderUseCaseHandler;

    @KafkaListener(id = "order-complete-requested", idIsGroup = false, topics = TopicNames.ORDER_COMPLETE_REQUESTED)
    public void onMessage(final String message) {

        final OrderflowEvent<OrderCompleteRequestedPayload> event = eventJsonReader.read(message, OrderCompleteRequestedPayload.class);
        final CompleteOrderUseCase useCase = OrderCompleteRequestedPayloadToUseCaseMapper.toUseCase(event.payload());

        inboxProcessor.process(InboxMessage.of(CONSUMER, event.metadata()), () -> completeOrderUseCaseHandler.handle(useCase));

    }
}
