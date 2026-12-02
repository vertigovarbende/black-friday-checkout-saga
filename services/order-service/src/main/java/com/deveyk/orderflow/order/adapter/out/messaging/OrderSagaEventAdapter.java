package com.deveyk.orderflow.order.adapter.out.messaging;

import com.deveyk.orderflow.order.application.order.port.OrderSagaEventPort;
import com.deveyk.orderflow.order.domain.order.model.Order;
import com.deveyk.orderflow.shared.messaging.EventBuilder;
import com.deveyk.orderflow.shared.messaging.EventDefinition;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.EventSourceNames;
import com.deveyk.orderflow.shared.outbox.port.OutboxEventPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class OrderSagaEventAdapter implements OrderSagaEventPort {

    private final EventBuilder eventBuilder;
    private final OutboxEventPort outboxEventPort;

    @Override
    public void publishOrderCompleted(final Order order) {
        append(EventDefinitions.ORDER_COMPLETED, order, OrderToOrderCompletedPayloadMapper.toPayload(order));
    }

    @Override
    public void publishOrderCancelled(final Order order) {
        append(EventDefinitions.ORDER_CANCELLED, order, OrderToOrderCancelledPayloadMapper.toPayload(order));
    }

    private void append(final EventDefinition definition, final Order order, final Object payload) {
        outboxEventPort.append(definition.topic(), eventBuilder
                .newEvent(definition, order.getId().value().toString(), payload)
                .withSource(EventSourceNames.ORDER_SERVICE)
                .build());
    }
}
