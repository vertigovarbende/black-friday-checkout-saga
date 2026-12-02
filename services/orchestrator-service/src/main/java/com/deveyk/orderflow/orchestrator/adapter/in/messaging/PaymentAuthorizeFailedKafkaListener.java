package com.deveyk.orderflow.orchestrator.adapter.in.messaging;

import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyPaymentAuthorizeFailedUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import com.deveyk.orderflow.shared.inbox.port.InboxMessage;
import com.deveyk.orderflow.shared.inbox.support.InboxProcessor;
import com.deveyk.orderflow.shared.messaging.EventJsonReader;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentAuthorizeFailedPayload;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

// T3'ün reddi: COMPENSATING · C2, stock.release.requested (sebep PAYMENT_DECLINED).
// Geçilmiş adımın ya da telafide gelen ileri adımın cevabı yok sayılır (§5); saga yoksa not-found → kısa retry → DLT.
@Component
@RequiredArgsConstructor
class PaymentAuthorizeFailedKafkaListener {

    static final String CONSUMER = "orchestrator-service.payment-authorize-failed";

    private final EventJsonReader eventJsonReader;
    private final InboxProcessor inboxProcessor;
    private final UseCaseHandler<CheckoutSaga, ApplyPaymentAuthorizeFailedUseCase> applyPaymentAuthorizeFailedUseCaseHandler;

    @KafkaListener(id = "payment-authorize-failed", idIsGroup = false, topics = TopicNames.PAYMENT_AUTHORIZE_FAILED)
    public void onMessage(final String message) {

        final OrderflowEvent<PaymentAuthorizeFailedPayload> event = eventJsonReader.read(message, PaymentAuthorizeFailedPayload.class);
        final ApplyPaymentAuthorizeFailedUseCase useCase = PaymentAuthorizeFailedPayloadToUseCaseMapper.toUseCase(event);
        inboxProcessor.process(InboxMessage.of(CONSUMER, event.metadata()), () -> applyPaymentAuthorizeFailedUseCaseHandler.handle(useCase));

    }
}
