package com.deveyk.orderflow.order.application.order.port;

import com.deveyk.orderflow.order.domain.order.model.Order;

// Saga komutlarına cevaplar: T5 → order.completed, C1 → order.cancelled (checkout-saga.md §3). order.created saga'yı
// başlatır ama bir komuta cevap değildir; OrderDomainEventPort'ta kalır.
public interface OrderSagaEventPort {

    void publishOrderCompleted(Order order);

    void publishOrderCancelled(Order order);
}
