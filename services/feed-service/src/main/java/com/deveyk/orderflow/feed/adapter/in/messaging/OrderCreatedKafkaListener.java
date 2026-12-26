package com.deveyk.orderflow.feed.adapter.in.messaging;

import com.deveyk.orderflow.feed.application.feed.usecase.RecordFeedEventUseCase;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEntryId;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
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
    private final UseCaseHandler<FeedEntryId, RecordFeedEventUseCase> recordFeedEventUseCaseHandler;

    @KafkaListener(id = "order-created", idIsGroup = false, topics = TopicNames.ORDER_CREATED)
    public void onMessage(final String message) {

        final OrderflowEvent<OrderCreatedPayload> event = eventJsonReader.read(message, OrderCreatedPayload.class);
        final RecordFeedEventUseCase useCase = OrderCreatedPayloadToUseCaseMapper.toUseCase(event);

        MessageMdc.run(CONSUMER, event.metadata(), () -> recordFeedEventUseCaseHandler.handle(useCase));

    }
}
