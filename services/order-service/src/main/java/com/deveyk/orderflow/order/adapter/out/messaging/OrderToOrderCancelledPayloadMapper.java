package com.deveyk.orderflow.order.adapter.out.messaging;

import com.deveyk.orderflow.order.domain.order.model.Order;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCancelledPayload;

final class OrderToOrderCancelledPayloadMapper {

    private OrderToOrderCancelledPayloadMapper() {
    }

    // reason siparişte saklanan ilk sebeptir, cancelledAt son değişiklik: yeniden yayında ikisi de aynı kalır.
    static OrderCancelledPayload toPayload(final Order order) {
        return OrderCancelledPayload.builder()
                .orderId(order.getId().value())
                .customerId(order.getCustomerId().value())
                .reason(order.getCancellationReason().orElseThrow().name())
                .cancelledAt(order.getLastModifiedAt())
                .build();
    }
}
