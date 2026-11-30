package com.deveyk.orderflow.payment.adapter.in.messaging;

import com.deveyk.orderflow.payment.application.payment.usecase.AuthorizePaymentUseCase;
import com.deveyk.orderflow.payment.domain.payment.model.Payment;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import com.deveyk.orderflow.shared.inbox.port.InboxMessage;
import com.deveyk.orderflow.shared.inbox.support.InboxProcessor;
import com.deveyk.orderflow.shared.messaging.EventJsonReader;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentAuthorizeRequestedPayload;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

// Saga T3. Cevap (payment.authorized | payment.authorize.failed) handler'da, inbox'ın transaction'ında outbox'a yazılır.
@Component
@RequiredArgsConstructor
class PaymentAuthorizeRequestedKafkaListener {

    static final String CONSUMER = "payment-service.payment-authorize-requested";

    private final EventJsonReader eventJsonReader;
    private final InboxProcessor inboxProcessor;
    private final UseCaseHandler<Payment, AuthorizePaymentUseCase> authorizePaymentUseCaseHandler;

    @KafkaListener(id = "payment-authorize-requested", idIsGroup = false, topics = TopicNames.PAYMENT_AUTHORIZE_REQUESTED)
    public void onMessage(final String message) {

        final OrderflowEvent<PaymentAuthorizeRequestedPayload> event = eventJsonReader.read(message, PaymentAuthorizeRequestedPayload.class);
        final AuthorizePaymentUseCase useCase = PaymentAuthorizeRequestedPayloadToUseCaseMapper.toUseCase(event.payload());

        inboxProcessor.process(InboxMessage.of(CONSUMER, event.metadata()), () -> authorizePaymentUseCaseHandler.handle(useCase));

    }
}
