package com.deveyk.orderflow.feed.adapter.in.messaging;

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

    static final String CONSUMER = "feed-service.order-completed";

    private final EventJsonReader eventJsonReader;
    private final FeedEventRecorder feedEventRecorder;

    @KafkaListener(id = "order-completed", idIsGroup = false, topics = TopicNames.ORDER_COMPLETED)
    public void onMessage(final String message) {

        final OrderflowEvent<OrderCompletedPayload> event = eventJsonReader.read(message, OrderCompletedPayload.class);
        feedEventRecorder.record(CONSUMER, event.metadata(), () -> FeedEventPayloadToUseCaseMapper.orderCompleted(event.metadata(), event.payload()));

    }
}
