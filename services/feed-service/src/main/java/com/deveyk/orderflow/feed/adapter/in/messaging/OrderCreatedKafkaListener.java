package com.deveyk.orderflow.feed.adapter.in.messaging;

import com.deveyk.orderflow.shared.messaging.EventJsonReader;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCreatedPayload;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class OrderCreatedKafkaListener {

    static final String CONSUMER = "feed-service.order-created";

    private final EventJsonReader eventJsonReader;
    private final FeedEventRecorder feedEventRecorder;

    @KafkaListener(id = "order-created", idIsGroup = false, topics = TopicNames.ORDER_CREATED)
    public void onMessage(final String message) {

        final OrderflowEvent<OrderCreatedPayload> event = eventJsonReader.read(message, OrderCreatedPayload.class);
        feedEventRecorder.record(CONSUMER, event.metadata(), () -> FeedEventPayloadToUseCaseMapper.orderCreated(event.metadata(), event.payload()));

    }
}
