package com.deveyk.orderflow.order.application.order.model;

import com.deveyk.orderflow.order.domain.common.model.ProductId;
import com.deveyk.orderflow.order.domain.common.model.Quantity;
import com.deveyk.orderflow.order.domain.product.model.FlashSale;

// Kapıdan geçecek bir sipariş satırı: hangi satışın kapısı (ürün + satış) ve kaç adet (09 §6).
public record FlashSaleGateLine(ProductId productId, FlashSale flashSale, Quantity quantity) {

}
