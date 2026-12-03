package com.deveyk.orderflow.order.application.order.port;

import com.deveyk.orderflow.order.domain.order.model.Order;

import java.time.Instant;

// order-service'in saga'ya gönderdiği komut: müşterinin iptal isteği (event-catalog.md §1, checkout-saga.md §4).
// Komut olduğu için ne domain olayı (OrderDomainEventPort) ne de bir komuta cevap (OrderSagaEventPort).
public interface OrderSagaCommandPort {

    void requestCheckoutCancel(Order order, Instant requestedAt);
}
