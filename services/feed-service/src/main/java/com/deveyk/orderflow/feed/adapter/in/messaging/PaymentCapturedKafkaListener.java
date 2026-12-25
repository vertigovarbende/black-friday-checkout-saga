package com.deveyk.orderflow.feed.adapter.in.messaging;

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
    private final FeedEventRecorder feedEventRecorder;

    @KafkaListener(id = "payment-captured", idIsGroup = false, topics = TopicNames.PAYMENT_CAPTURED)
    public void onMessage(final String message) {

        final OrderflowEvent<PaymentCapturedPayload> event = eventJsonReader.read(message, PaymentCapturedPayload.class);
        feedEventRecorder.record(CONSUMER, event.metadata(), () -> FeedEventPayloadToUseCaseMapper.paymentCaptured(event.metadata(), event.payload()));

    }
}
