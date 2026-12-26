package com.deveyk.orderflow.feed.adapter.in.messaging;

import com.deveyk.orderflow.feed.application.feed.usecase.RecordFeedEventUseCase;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEntryId;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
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
    private final UseCaseHandler<FeedEntryId, RecordFeedEventUseCase> recordFeedEventUseCaseHandler;

    @KafkaListener(id = "order-completed", idIsGroup = false, topics = TopicNames.ORDER_COMPLETED)
    public void onMessage(final String message) {

        final OrderflowEvent<OrderCompletedPayload> event = eventJsonReader.read(message, OrderCompletedPayload.class);
        final RecordFeedEventUseCase useCase = OrderCompletedPayloadToUseCaseMapper.toUseCase(event);

        MessageMdc.run(CONSUMER, event.metadata(), () -> recordFeedEventUseCaseHandler.handle(useCase));

    }
}
