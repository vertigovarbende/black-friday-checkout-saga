package com.deveyk.orderflow.order.application.order.port;

import com.deveyk.orderflow.order.domain.common.model.ProductId;
import com.deveyk.orderflow.order.domain.order.model.Order;
import com.deveyk.orderflow.order.domain.order.model.OrderId;

import java.time.Instant;
import java.util.Optional;

public interface OrderReadPort {

    Optional<Order> findById(OrderId orderId);

    // since'den (dahil) beri verilen siparişlerde ürünün toplam adedi, durumdan bağımsız (iptal edilenler de):
    // stok kapısı geri sayılmadığı için kapının değeri satışın miktarı eksi bu toplamdır (09 §6).
    long sumQuantityOrderedSince(ProductId productId, Instant since);
}
