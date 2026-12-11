package com.deveyk.orderflow.notification.adapter.in.messaging;

import com.deveyk.orderflow.notification.application.notification.usecase.NotifyOrderCompletedUseCase;
import com.deveyk.orderflow.notification.domain.notification.model.Notification;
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

@Component
@RequiredArgsConstructor
class OrderCompletedKafkaListener {

    static final String CONSUMER = "notification-service.order-completed";

    private final EventJsonReader eventJsonReader;
    private final InboxProcessor inboxProcessor;
    private final UseCaseHandler<Notification, NotifyOrderCompletedUseCase> notifyOrderCompletedUseCaseHandler;

    @KafkaListener(id = "order-completed", idIsGroup = false, topics = TopicNames.ORDER_COMPLETED)
    public void onMessage(final String message) {

        final OrderflowEvent<OrderCompletedPayload> event = eventJsonReader.read(message, OrderCompletedPayload.class);
        final NotifyOrderCompletedUseCase useCase = OrderCompletedPayloadToUseCaseMapper.toUseCase(event.payload());

        inboxProcessor.process(InboxMessage.of(CONSUMER, event.metadata()), () -> notifyOrderCompletedUseCaseHandler.handle(useCase));

    }
}
