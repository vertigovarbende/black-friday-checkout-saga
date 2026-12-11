package com.deveyk.orderflow.orchestrator.adapter.in.messaging;

import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyPaymentAuthorizedUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import com.deveyk.orderflow.shared.inbox.port.InboxMessage;
import com.deveyk.orderflow.shared.inbox.support.InboxProcessor;
import com.deveyk.orderflow.shared.messaging.EventJsonReader;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentAuthorizedPayload;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

// T3'ün cevabı: RUNNING · T4, payment.capture.requested (dönüşü olmayan nokta).
// Geçilmiş adımın ya da telafide gelen ileri adımın cevabı yok sayılır (§5); saga yoksa not-found → kısa retry → DLT.
@Component
@RequiredArgsConstructor
class PaymentAuthorizedKafkaListener {

    static final String CONSUMER = "orchestrator-service.payment-authorized";

    private final EventJsonReader eventJsonReader;
    private final InboxProcessor inboxProcessor;
    private final UseCaseHandler<CheckoutSaga, ApplyPaymentAuthorizedUseCase> applyPaymentAuthorizedUseCaseHandler;

    @KafkaListener(id = "payment-authorized", idIsGroup = false, topics = TopicNames.PAYMENT_AUTHORIZED)
    public void onMessage(final String message) {

        final OrderflowEvent<PaymentAuthorizedPayload> event = eventJsonReader.read(message, PaymentAuthorizedPayload.class);
        final ApplyPaymentAuthorizedUseCase useCase = PaymentAuthorizedPayloadToUseCaseMapper.toUseCase(event);
        inboxProcessor.process(InboxMessage.of(CONSUMER, event.metadata()), () -> applyPaymentAuthorizedUseCaseHandler.handle(useCase));

    }
}
