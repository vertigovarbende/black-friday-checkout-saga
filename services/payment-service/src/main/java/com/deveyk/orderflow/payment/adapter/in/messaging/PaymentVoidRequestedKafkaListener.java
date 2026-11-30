package com.deveyk.orderflow.payment.adapter.in.messaging;

import com.deveyk.orderflow.payment.application.payment.usecase.VoidPaymentUseCase;
import com.deveyk.orderflow.payment.domain.payment.model.Payment;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import com.deveyk.orderflow.shared.inbox.port.InboxMessage;
import com.deveyk.orderflow.shared.inbox.support.InboxProcessor;
import com.deveyk.orderflow.shared.messaging.EventJsonReader;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentVoidRequestedPayload;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

// Telafi C3. Cevap (payment.voided) her durumda yayınlanır; authorize'dan önce gelirse kapanış kaydı açılır.
@Component
@RequiredArgsConstructor
class PaymentVoidRequestedKafkaListener {

    static final String CONSUMER = "payment-service.payment-void-requested";

    private final EventJsonReader eventJsonReader;
    private final InboxProcessor inboxProcessor;
    private final UseCaseHandler<Payment, VoidPaymentUseCase> voidPaymentUseCaseHandler;

    @KafkaListener(id = "payment-void-requested", idIsGroup = false, topics = TopicNames.PAYMENT_VOID_REQUESTED)
    public void onMessage(final String message) {

        final OrderflowEvent<PaymentVoidRequestedPayload> event = eventJsonReader.read(message, PaymentVoidRequestedPayload.class);
        final VoidPaymentUseCase useCase = PaymentVoidRequestedPayloadToUseCaseMapper.toUseCase(event.payload());

        inboxProcessor.process(InboxMessage.of(CONSUMER, event.metadata()), () -> voidPaymentUseCaseHandler.handle(useCase));

    }
}
