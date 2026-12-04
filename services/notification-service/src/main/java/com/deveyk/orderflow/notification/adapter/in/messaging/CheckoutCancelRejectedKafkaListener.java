package com.deveyk.orderflow.notification.adapter.in.messaging;

import com.deveyk.orderflow.notification.application.notification.usecase.NotifyCancelRejectedUseCase;
import com.deveyk.orderflow.notification.domain.notification.model.Notification;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import com.deveyk.orderflow.shared.inbox.port.InboxMessage;
import com.deveyk.orderflow.shared.inbox.support.InboxProcessor;
import com.deveyk.orderflow.shared.messaging.EventJsonReader;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.checkout.CheckoutCancelRejectedPayload;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class CheckoutCancelRejectedKafkaListener {

    static final String CONSUMER = "notification-service.checkout-cancel-rejected";

    private final EventJsonReader eventJsonReader;
    private final InboxProcessor inboxProcessor;
    private final UseCaseHandler<Notification, NotifyCancelRejectedUseCase> notifyCancelRejectedUseCaseHandler;

    @KafkaListener(id = "checkout-cancel-rejected", idIsGroup = false, topics = TopicNames.CHECKOUT_CANCEL_REJECTED)
    public void onMessage(final String message) {

        final OrderflowEvent<CheckoutCancelRejectedPayload> event = eventJsonReader.read(message, CheckoutCancelRejectedPayload.class);
        final NotifyCancelRejectedUseCase useCase = CheckoutCancelRejectedPayloadToUseCaseMapper.toUseCase(event.payload());

        inboxProcessor.process(InboxMessage.of(CONSUMER, event.metadata()), () -> notifyCancelRejectedUseCaseHandler.handle(useCase));

    }
}
