package com.deveyk.orderflow.notification.adapter.in.messaging;

import com.deveyk.orderflow.notification.application.notification.usecase.NotifyOrderCancelledUseCase;
import com.deveyk.orderflow.notification.domain.notification.model.Notification;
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

@Component
@RequiredArgsConstructor
class OrderCancelledKafkaListener {

    static final String CONSUMER = "notification-service.order-cancelled";

    private final EventJsonReader eventJsonReader;
    private final InboxProcessor inboxProcessor;
    private final UseCaseHandler<Notification, NotifyOrderCancelledUseCase> notifyOrderCancelledUseCaseHandler;

    @KafkaListener(id = "order-cancelled", idIsGroup = false, topics = TopicNames.ORDER_CANCELLED)
    public void onMessage(final String message) {

        final OrderflowEvent<OrderCancelledPayload> event = eventJsonReader.read(message, OrderCancelledPayload.class);
        final NotifyOrderCancelledUseCase useCase = OrderCancelledPayloadToUseCaseMapper.toUseCase(event.payload());

        inboxProcessor.process(InboxMessage.of(CONSUMER, event.metadata()), () -> notifyOrderCancelledUseCaseHandler.handle(useCase));

    }
}
