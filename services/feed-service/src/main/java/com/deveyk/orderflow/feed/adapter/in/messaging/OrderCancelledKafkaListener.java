package com.deveyk.orderflow.feed.adapter.in.messaging;

import com.deveyk.orderflow.feed.application.feed.usecase.RecordFeedEventUseCase;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEntryId;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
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

    static final String CONSUMER = "feed-service.order-cancelled";

    private final EventJsonReader eventJsonReader;
    private final UseCaseHandler<FeedEntryId, RecordFeedEventUseCase> recordFeedEventUseCaseHandler;

    @KafkaListener(id = "order-cancelled", idIsGroup = false, topics = TopicNames.ORDER_CANCELLED)
    public void onMessage(final String message) {

        final OrderflowEvent<OrderCancelledPayload> event = eventJsonReader.read(message, OrderCancelledPayload.class);
        final RecordFeedEventUseCase useCase = OrderCancelledPayloadToUseCaseMapper.toUseCase(event);

        MessageMdc.run(CONSUMER, event.metadata(), () -> recordFeedEventUseCaseHandler.handle(useCase));

    }
}
