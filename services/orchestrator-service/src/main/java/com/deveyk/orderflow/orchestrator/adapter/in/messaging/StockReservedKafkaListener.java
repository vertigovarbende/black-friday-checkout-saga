package com.deveyk.orderflow.orchestrator.adapter.in.messaging;

import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyStockReservedUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import com.deveyk.orderflow.shared.inbox.port.InboxMessage;
import com.deveyk.orderflow.shared.inbox.support.InboxProcessor;
import com.deveyk.orderflow.shared.messaging.EventJsonReader;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.stock.StockReservedPayload;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

// T2'nin cevabı: RUNNING · T3, payment.authorize.requested (checkout-saga.md §3).
// Geçilmiş adımın ya da telafide gelen ileri adımın cevabı yok sayılır (§5); saga yoksa not-found → kısa retry → DLT.
@Component
@RequiredArgsConstructor
class StockReservedKafkaListener {

    static final String CONSUMER = "orchestrator-service.stock-reserved";

    private final EventJsonReader eventJsonReader;
    private final InboxProcessor inboxProcessor;
    private final UseCaseHandler<CheckoutSaga, ApplyStockReservedUseCase> applyStockReservedUseCaseHandler;

    @KafkaListener(id = "stock-reserved", idIsGroup = false, topics = TopicNames.STOCK_RESERVED)
    public void onMessage(final String message) {

        final OrderflowEvent<StockReservedPayload> event = eventJsonReader.read(message, StockReservedPayload.class);
        final ApplyStockReservedUseCase useCase = StockReservedPayloadToUseCaseMapper.toUseCase(event);
        inboxProcessor.process(InboxMessage.of(CONSUMER, event.metadata()), () -> applyStockReservedUseCaseHandler.handle(useCase));

    }
}
