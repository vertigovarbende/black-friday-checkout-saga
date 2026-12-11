package com.deveyk.orderflow.orchestrator.adapter.in.messaging;

import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyPaymentVoidedUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import com.deveyk.orderflow.shared.inbox.port.InboxMessage;
import com.deveyk.orderflow.shared.inbox.support.InboxProcessor;
import com.deveyk.orderflow.shared.messaging.EventJsonReader;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentVoidedPayload;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

// C3'ün cevabı: COMPENSATING · C2, stock.release.requested.
// Geçilmiş adımın ya da telafide gelen ileri adımın cevabı yok sayılır (§5); saga yoksa not-found → kısa retry → DLT.
@Component
@RequiredArgsConstructor
class PaymentVoidedKafkaListener {

    static final String CONSUMER = "orchestrator-service.payment-voided";

    private final EventJsonReader eventJsonReader;
    private final InboxProcessor inboxProcessor;
    private final UseCaseHandler<CheckoutSaga, ApplyPaymentVoidedUseCase> applyPaymentVoidedUseCaseHandler;

    @KafkaListener(id = "payment-voided", idIsGroup = false, topics = TopicNames.PAYMENT_VOIDED)
    public void onMessage(final String message) {

        final OrderflowEvent<PaymentVoidedPayload> event = eventJsonReader.read(message, PaymentVoidedPayload.class);
        final ApplyPaymentVoidedUseCase useCase = PaymentVoidedPayloadToUseCaseMapper.toUseCase(event);
        inboxProcessor.process(InboxMessage.of(CONSUMER, event.metadata()), () -> applyPaymentVoidedUseCaseHandler.handle(useCase));

    }
}
