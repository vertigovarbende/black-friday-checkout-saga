package com.deveyk.orderflow.order.domain.product.model;

import com.deveyk.orderflow.order.domain.common.model.Quantity;
import com.deveyk.orderflow.order.domain.product.exception.ProductSnapshotErrorCode;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;

import java.time.Instant;

// product-service'in tanımladığı flash sale'in kopyası (09 §6). Satış sürerken ürünün siparişleri stok kapısından geçer;
// kapının key'i startsAt'i içerir: yeni tanımlanan satış yeni bir kapı açar.
public record FlashSale(Quantity quantity, Instant startsAt, Instant endsAt) {

    public FlashSale {

        if (quantity == null || !quantity.isPositive()) {
            throw new DomainValidationException(ProductSnapshotErrorCode.FLASH_SALE_QUANTITY_INVALID, String.valueOf(quantity));
        }

        if (startsAt == null || endsAt == null || !endsAt.isAfter(startsAt)) {
            throw new DomainValidationException(ProductSnapshotErrorCode.FLASH_SALE_PERIOD_INVALID, String.valueOf(startsAt), String.valueOf(endsAt));
        }
    }

    // [startsAt, endsAt)
    public boolean isActiveAt(final Instant now) {
        return !now.isBefore(startsAt) && now.isBefore(endsAt);
    }
}
