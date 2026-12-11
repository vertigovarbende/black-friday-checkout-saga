package com.deveyk.orderflow.order.adapter.out.messaging;

import com.deveyk.orderflow.order.domain.common.model.Money;
import com.deveyk.orderflow.order.domain.order.model.Order;
import com.deveyk.orderflow.shared.messaging.contract.MoneyAmount;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCompletedPayload;

final class OrderToOrderCompletedPayloadMapper {

    private OrderToOrderCompletedPayloadMapper() {
    }

    // completedAt siparişin son değişikliğidir: cevap yeniden yayınlansa da ilk tamamlanma zamanı gider.
    static OrderCompletedPayload toPayload(final Order order) {
        final Money total = order.getTotal();
        return OrderCompletedPayload.builder()
                .orderId(order.getId().value())
                .customerId(order.getCustomerId().value())
                .totalAmount(MoneyAmount.of(total.amount(), total.currency()))
                .completedAt(order.getLastModifiedAt())
                .build();
    }
}
