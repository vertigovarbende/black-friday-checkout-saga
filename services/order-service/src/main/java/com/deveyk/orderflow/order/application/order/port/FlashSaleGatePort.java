package com.deveyk.orderflow.order.application.order.port;

import com.deveyk.orderflow.order.application.order.model.FlashSaleGateLine;
import com.deveyk.orderflow.order.application.order.model.FlashSaleGateResult;
import com.deveyk.orderflow.order.domain.common.model.ProductId;
import com.deveyk.orderflow.order.domain.common.model.Quantity;
import com.deveyk.orderflow.order.domain.product.model.FlashSale;

import java.util.List;

// Flash sale stok kapısı (09 §6): ön filtre, kesin kontrol product-service'in rezervasyonunda. Kapı geri sayılmaz.
// Kapının deposu yoksa (Redis) iki metot da teknik hata fırlatır: fail-closed, 503.
public interface FlashSaleGatePort {

    // Satırları tek atomik adımda düşer: hepsi ya da hiçbiri, kapı eksiye inmez.
    FlashSaleGateResult take(List<FlashSaleGateLine> lines);

    // Satışın kapısı yoksa remaining ile kurar, varsa dokunmaz (iki instance aynı anda kurarsa ilki kazanır).
    void seed(ProductId productId, FlashSale flashSale, Quantity remaining);
}
