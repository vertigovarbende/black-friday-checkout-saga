package com.deveyk.orderflow.order.adapter.in.messaging;

import com.deveyk.orderflow.order.application.order.usecase.CancelOrderUseCase;
import com.deveyk.orderflow.order.domain.order.model.Order;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import com.deveyk.orderflow.shared.inbox.port.InboxMessage;
import com.deveyk.orderflow.shared.inbox.support.InboxProcessor;
import com.deveyk.orderflow.shared.messaging.EventJsonReader;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCancelRequestedPayload;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class OrderCancelRequestedKafkaListener {

    static final String CONSUMER = "order-service.order-cancel-requested";

    private final EventJsonReader eventJsonReader;
    private final InboxProcessor inboxProcessor;
    private final UseCaseHandler<Order, CancelOrderUseCase> cancelOrderUseCaseHandler;

    @KafkaListener(id = "order-cancel-requested", idIsGroup = false, topics = TopicNames.ORDER_CANCEL_REQUESTED)
    public void onMessage(final String message) {

        final OrderflowEvent<OrderCancelRequestedPayload> event = eventJsonReader.read(message, OrderCancelRequestedPayload.class);
        final CancelOrderUseCase useCase = OrderCancelRequestedPayloadToUseCaseMapper.toUseCase(event.payload());

        inboxProcessor.process(InboxMessage.of(CONSUMER, event.metadata()), () -> cancelOrderUseCaseHandler.handle(useCase));

    }
}
