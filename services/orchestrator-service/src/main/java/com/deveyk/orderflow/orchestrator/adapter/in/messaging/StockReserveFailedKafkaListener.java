package com.deveyk.orderflow.orchestrator.adapter.in.messaging;

import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyStockReserveFailedUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import com.deveyk.orderflow.shared.inbox.port.InboxMessage;
import com.deveyk.orderflow.shared.inbox.support.InboxProcessor;
import com.deveyk.orderflow.shared.messaging.EventJsonReader;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.stock.StockReserveFailedPayload;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

// T2'nin reddi: COMPENSATING · C1, order.cancel.requested (sebep: ret sebebi).
// Geçilmiş adımın ya da telafide gelen ileri adımın cevabı yok sayılır (§5); saga yoksa not-found → kısa retry → DLT.
@Component
@RequiredArgsConstructor
class StockReserveFailedKafkaListener {

    static final String CONSUMER = "orchestrator-service.stock-reserve-failed";

    private final EventJsonReader eventJsonReader;
    private final InboxProcessor inboxProcessor;
    private final UseCaseHandler<CheckoutSaga, ApplyStockReserveFailedUseCase> applyStockReserveFailedUseCaseHandler;

    @KafkaListener(id = "stock-reserve-failed", idIsGroup = false, topics = TopicNames.STOCK_RESERVE_FAILED)
    public void onMessage(final String message) {

        final OrderflowEvent<StockReserveFailedPayload> event = eventJsonReader.read(message, StockReserveFailedPayload.class);
        final ApplyStockReserveFailedUseCase useCase = StockReserveFailedPayloadToUseCaseMapper.toUseCase(event);
        inboxProcessor.process(InboxMessage.of(CONSUMER, event.metadata()), () -> applyStockReserveFailedUseCaseHandler.handle(useCase));

    }
}
