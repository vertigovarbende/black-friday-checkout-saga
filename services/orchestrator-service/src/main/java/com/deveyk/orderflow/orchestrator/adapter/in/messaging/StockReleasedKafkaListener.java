package com.deveyk.orderflow.orchestrator.adapter.in.messaging;

import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyStockReleasedUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import com.deveyk.orderflow.shared.inbox.port.InboxMessage;
import com.deveyk.orderflow.shared.inbox.support.InboxProcessor;
import com.deveyk.orderflow.shared.messaging.EventJsonReader;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.stock.StockReleasedPayload;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

// C2'nin cevabı: COMPENSATING · C1, order.cancel.requested.
// Geçilmiş adımın ya da telafide gelen ileri adımın cevabı yok sayılır (§5); saga yoksa not-found → kısa retry → DLT.
@Component
@RequiredArgsConstructor
class StockReleasedKafkaListener {

    static final String CONSUMER = "orchestrator-service.stock-released";

    private final EventJsonReader eventJsonReader;
    private final InboxProcessor inboxProcessor;
    private final UseCaseHandler<CheckoutSaga, ApplyStockReleasedUseCase> applyStockReleasedUseCaseHandler;

    @KafkaListener(id = "stock-released", idIsGroup = false, topics = TopicNames.STOCK_RELEASED)
    public void onMessage(final String message) {

        final OrderflowEvent<StockReleasedPayload> event = eventJsonReader.read(message, StockReleasedPayload.class);
        final ApplyStockReleasedUseCase useCase = StockReleasedPayloadToUseCaseMapper.toUseCase(event);
        inboxProcessor.process(InboxMessage.of(CONSUMER, event.metadata()), () -> applyStockReleasedUseCaseHandler.handle(useCase));

    }
}
