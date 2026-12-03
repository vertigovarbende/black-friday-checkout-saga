package com.deveyk.orderflow.orchestrator.adapter.out.messaging;

import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaEventPort;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CancelRejectionReason;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.shared.messaging.EventBuilder;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.EventSourceNames;
import com.deveyk.orderflow.shared.outbox.port.OutboxEventPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class CheckoutSagaEventAdapter implements CheckoutSagaEventPort {

    private final EventBuilder eventBuilder;
    private final OutboxEventPort outboxEventPort;

    @Override
    public void publishCancelRejected(final CheckoutSaga saga, final CancelRejectionReason reason) {
        outboxEventPort.append(EventDefinitions.CHECKOUT_CANCEL_REJECTED.topic(), eventBuilder
                .newEvent(EventDefinitions.CHECKOUT_CANCEL_REJECTED, saga.getId().value().toString(), CheckoutSagaToCheckoutCancelRejectedPayloadMapper.toPayload(saga, reason))
                .withSource(EventSourceNames.ORCHESTRATOR_SERVICE)
                .build());
    }
}
