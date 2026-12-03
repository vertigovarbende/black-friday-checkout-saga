package com.deveyk.orderflow.order.adapter.out.messaging;

import com.deveyk.orderflow.order.domain.order.model.Order;
import com.deveyk.orderflow.shared.messaging.contract.checkout.CheckoutCancelRequestedPayload;

import java.time.Instant;

final class OrderToCheckoutCancelRequestedPayloadMapper {

    private OrderToCheckoutCancelRequestedPayloadMapper() {
    }

    static CheckoutCancelRequestedPayload toPayload(final Order order, final Instant requestedAt) {
        return CheckoutCancelRequestedPayload.builder()
                .orderId(order.getId().value())
                .customerId(order.getCustomerId().value())
                .requestedAt(requestedAt)
                .build();
    }
}
