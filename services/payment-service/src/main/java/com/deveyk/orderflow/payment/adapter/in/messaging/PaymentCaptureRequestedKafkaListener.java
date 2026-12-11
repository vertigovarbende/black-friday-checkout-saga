package com.deveyk.orderflow.payment.adapter.in.messaging;

import com.deveyk.orderflow.payment.application.payment.usecase.CapturePaymentUseCase;
import com.deveyk.orderflow.payment.domain.payment.model.Payment;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import com.deveyk.orderflow.shared.inbox.port.InboxMessage;
import com.deveyk.orderflow.shared.inbox.support.InboxProcessor;
import com.deveyk.orderflow.shared.messaging.EventJsonReader;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentCaptureRequestedPayload;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

// Saga T4. Ödeme yoksa not-found → kısa retry → DLT; zaten CAPTURED ise cevap yeniden yayınlanır.
@Component
@RequiredArgsConstructor
class PaymentCaptureRequestedKafkaListener {

    static final String CONSUMER = "payment-service.payment-capture-requested";

    private final EventJsonReader eventJsonReader;
    private final InboxProcessor inboxProcessor;
    private final UseCaseHandler<Payment, CapturePaymentUseCase> capturePaymentUseCaseHandler;

    @KafkaListener(id = "payment-capture-requested", idIsGroup = false, topics = TopicNames.PAYMENT_CAPTURE_REQUESTED)
    public void onMessage(final String message) {

        final OrderflowEvent<PaymentCaptureRequestedPayload> event = eventJsonReader.read(message, PaymentCaptureRequestedPayload.class);
        final CapturePaymentUseCase useCase = PaymentCaptureRequestedPayloadToUseCaseMapper.toUseCase(event.payload());

        inboxProcessor.process(InboxMessage.of(CONSUMER, event.metadata()), () -> capturePaymentUseCaseHandler.handle(useCase));

    }
}
