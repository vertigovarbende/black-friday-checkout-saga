package com.deveyk.orderflow.order.adapter.out.messaging;

import com.deveyk.orderflow.order.application.order.port.OrderSagaCommandPort;
import com.deveyk.orderflow.order.domain.order.model.Order;
import com.deveyk.orderflow.shared.messaging.EventBuilder;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.EventSourceNames;
import com.deveyk.orderflow.shared.outbox.port.OutboxEventPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
@RequiredArgsConstructor
class OrderSagaCommandAdapter implements OrderSagaCommandPort {

    private final EventBuilder eventBuilder;
    private final OutboxEventPort outboxEventPort;

    // Key orderId: saga'nın diğer mesajlarıyla aynı.
    @Override
    public void requestCheckoutCancel(final Order order, final Instant requestedAt) {
        outboxEventPort.append(EventDefinitions.CHECKOUT_CANCEL_REQUESTED.topic(), eventBuilder
                .newEvent(EventDefinitions.CHECKOUT_CANCEL_REQUESTED, order.getId().value().toString(), OrderToCheckoutCancelRequestedPayloadMapper.toPayload(order, requestedAt))
                .withSource(EventSourceNames.ORDER_SERVICE)
                .build());
    }
}
