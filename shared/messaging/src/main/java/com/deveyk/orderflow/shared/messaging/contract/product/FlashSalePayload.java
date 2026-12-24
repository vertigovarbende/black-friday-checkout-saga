package com.deveyk.orderflow.shared.messaging.contract.product;

import lombok.Builder;

import java.time.Instant;

// product.changed'in opsiyonel alanı (09 §6): ürünün flash sale tanımı. Satış yoksa alan null.
@Builder
public record FlashSalePayload(Integer quantity,
                               Instant startsAt,
                               Instant endsAt) {

}
