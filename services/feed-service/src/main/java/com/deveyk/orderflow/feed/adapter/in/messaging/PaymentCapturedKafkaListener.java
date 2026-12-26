package com.deveyk.orderflow.feed.adapter.in.messaging;

import com.deveyk.orderflow.feed.application.feed.usecase.RecordFeedEventUseCase;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEntryId;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import com.deveyk.orderflow.shared.messaging.EventJsonReader;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentCapturedPayload;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class PaymentCapturedKafkaListener {

    static final String CONSUMER = "feed-service.payment-captured";

    private final EventJsonReader eventJsonReader;
    private final UseCaseHandler<FeedEntryId, RecordFeedEventUseCase> recordFeedEventUseCaseHandler;

    @KafkaListener(id = "payment-captured", idIsGroup = false, topics = TopicNames.PAYMENT_CAPTURED)
    public void onMessage(final String message) {

        final OrderflowEvent<PaymentCapturedPayload> event = eventJsonReader.read(message, PaymentCapturedPayload.class);
        final RecordFeedEventUseCase useCase = PaymentCapturedPayloadToUseCaseMapper.toUseCase(event);

        MessageMdc.run(CONSUMER, event.metadata(), () -> recordFeedEventUseCaseHandler.handle(useCase));

    }
}
