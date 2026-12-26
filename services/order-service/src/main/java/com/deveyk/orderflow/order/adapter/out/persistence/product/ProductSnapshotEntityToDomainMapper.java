package com.deveyk.orderflow.order.adapter.out.persistence.product;

import com.deveyk.orderflow.order.domain.common.model.Money;
import com.deveyk.orderflow.order.domain.common.model.ProductId;
import com.deveyk.orderflow.order.domain.common.model.Quantity;
import com.deveyk.orderflow.order.domain.product.model.FlashSale;
import com.deveyk.orderflow.order.domain.product.model.ProductSnapshot;

import java.util.Currency;

final class ProductSnapshotEntityToDomainMapper {

    private ProductSnapshotEntityToDomainMapper() {
    }

    static ProductSnapshot toDomain(final ProductSnapshotEntity entity) {
        return ProductSnapshot.rehydrate()
                .id(new ProductId(entity.getId()))
                .name(entity.getName())
                .unitPrice(new Money(entity.getUnitPrice(), Currency.getInstance(entity.getCurrency())))
                .flashSale(toFlashSale(entity))
                .productVersion(entity.getProductVersion())
                .version(entity.getVersion())
                .build();
    }

    private static FlashSale toFlashSale(final ProductSnapshotEntity entity) {

        if (entity.getFlashSaleQuantity() == null) {
            return null;
        }

        return new FlashSale(new Quantity(entity.getFlashSaleQuantity()), entity.getFlashSaleStartsAt(), entity.getFlashSaleEndsAt());
    }
}
