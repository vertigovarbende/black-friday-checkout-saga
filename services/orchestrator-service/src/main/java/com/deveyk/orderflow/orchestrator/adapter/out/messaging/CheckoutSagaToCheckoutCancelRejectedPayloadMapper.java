package com.deveyk.orderflow.orchestrator.adapter.out.messaging;

import com.deveyk.orderflow.orchestrator.domain.checkout.model.CancelRejectionReason;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.shared.messaging.contract.checkout.CheckoutCancelRejectedPayload;

final class CheckoutSagaToCheckoutCancelRejectedPayloadMapper {

    private CheckoutSagaToCheckoutCancelRejectedPayloadMapper() {
    }

    static CheckoutCancelRejectedPayload toPayload(final CheckoutSaga saga, final CancelRejectionReason reason) {
        return CheckoutCancelRejectedPayload.builder()
                .orderId(saga.getId().value())
                .customerId(saga.getCustomerId().value())
                .reason(reason.name())
                .build();
    }
}
