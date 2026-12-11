package com.deveyk.orderflow.orchestrator.adapter.in.messaging;

import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyPaymentCapturedUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import com.deveyk.orderflow.shared.inbox.port.InboxMessage;
import com.deveyk.orderflow.shared.inbox.support.InboxProcessor;
import com.deveyk.orderflow.shared.messaging.EventJsonReader;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentCapturedPayload;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

// T4'ün cevabı: RUNNING · T5, order.complete.requested.
// Geçilmiş adımın ya da telafide gelen ileri adımın cevabı yok sayılır (§5); saga yoksa not-found → kısa retry → DLT.
@Component
@RequiredArgsConstructor
class PaymentCapturedKafkaListener {

    static final String CONSUMER = "orchestrator-service.payment-captured";

    private final EventJsonReader eventJsonReader;
    private final InboxProcessor inboxProcessor;
    private final UseCaseHandler<CheckoutSaga, ApplyPaymentCapturedUseCase> applyPaymentCapturedUseCaseHandler;

    @KafkaListener(id = "payment-captured", idIsGroup = false, topics = TopicNames.PAYMENT_CAPTURED)
    public void onMessage(final String message) {

        final OrderflowEvent<PaymentCapturedPayload> event = eventJsonReader.read(message, PaymentCapturedPayload.class);
        final ApplyPaymentCapturedUseCase useCase = PaymentCapturedPayloadToUseCaseMapper.toUseCase(event);
        inboxProcessor.process(InboxMessage.of(CONSUMER, event.metadata()), () -> applyPaymentCapturedUseCaseHandler.handle(useCase));

    }
}
