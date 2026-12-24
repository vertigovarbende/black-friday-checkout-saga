package com.deveyk.orderflow.order.application.order.model;

import com.deveyk.orderflow.order.domain.common.model.ProductId;

import java.util.List;

// TAKEN: bütün satırlar düşüldü. SOLD_OUT: productIds'teki kapı yetmedi, hiçbir satır düşülmedi. MISSING: productIds'in
// kapısı kurulu değil (Redis boş açıldı ya da satışın ilk siparişi), hiçbir satır düşülmedi.
public record FlashSaleGateResult(Outcome outcome, List<ProductId> productIds) {

    public enum Outcome {
        TAKEN,
        SOLD_OUT,
        MISSING
    }

    private static final FlashSaleGateResult TAKEN = new FlashSaleGateResult(Outcome.TAKEN, List.of());

    public FlashSaleGateResult {
        productIds = List.copyOf(productIds);
    }

    public static FlashSaleGateResult taken() {
        return TAKEN;
    }

    public static FlashSaleGateResult soldOut(final ProductId productId) {
        return new FlashSaleGateResult(Outcome.SOLD_OUT, List.of(productId));
    }

    public static FlashSaleGateResult missing(final List<ProductId> productIds) {
        return new FlashSaleGateResult(Outcome.MISSING, productIds);
    }
}
