package com.deveyk.orderflow.shared.messaging.contract.product;

import com.deveyk.orderflow.shared.messaging.contract.MoneyAmount;
import lombok.Builder;

import java.util.UUID;

// productVersion: ürünün product-service'teki sürümü. Tüketici eski sürümü (yeniden yayın, geç gelen kopya) atlar.
// flashSale Faz 4 adım 5'te eklendi (geriye uyumlu: v1 kalır; eski tüketici bilmediği alanı yok sayar). Satış yoksa null.
@Builder
public record ProductChangedPayload(UUID productId,
                                    String name,
                                    MoneyAmount unitPrice,
                                    Long productVersion,
                                    FlashSalePayload flashSale) {

}
