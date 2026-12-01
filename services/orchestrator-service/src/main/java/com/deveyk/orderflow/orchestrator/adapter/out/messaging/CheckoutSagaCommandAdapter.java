package com.deveyk.orderflow.orchestrator.adapter.out.messaging;

import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaCommandPort;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaCommand;
import com.deveyk.orderflow.shared.messaging.EventBuilder;
import com.deveyk.orderflow.shared.messaging.EventSourceNames;
import com.deveyk.orderflow.shared.outbox.port.OutboxEventPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

// Saga'nın komutları outbox'a (event-catalog.md §2). key = aggregateId = orderId (§1); aggregate tipi komutu alan
// servisinki (stock, payment, order). Her gönderim yeni bir eventId alır.
@Component
@RequiredArgsConstructor
class CheckoutSagaCommandAdapter implements CheckoutSagaCommandPort {

    private final EventBuilder eventBuilder;
    private final OutboxEventPort outboxEventPort;

    @Override
    public void send(final SagaCommand command) {

        final SagaCommandMessage message = SagaCommandToMessageMapper.toMessage(command);

        outboxEventPort.append(message.definition().topic(), eventBuilder
                .newEvent(message.definition(), command.orderId().value().toString(), message.payload())
                .withSource(EventSourceNames.ORCHESTRATOR_SERVICE)
                .build());
    }
}
