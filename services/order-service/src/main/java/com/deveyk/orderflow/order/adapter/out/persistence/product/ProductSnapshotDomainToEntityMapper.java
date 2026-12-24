package com.deveyk.orderflow.order.adapter.out.persistence.product;

import com.deveyk.orderflow.order.domain.product.model.FlashSale;
import com.deveyk.orderflow.order.domain.product.model.ProductSnapshot;

final class ProductSnapshotDomainToEntityMapper {

    private ProductSnapshotDomainToEntityMapper() {
    }

    static ProductSnapshotEntity toNewEntity(final ProductSnapshot productSnapshot) {
        final ProductSnapshotEntity entity = ProductSnapshotEntity.builder()
                .id(productSnapshot.getId().value())
                .name(productSnapshot.getName())
                .unitPrice(productSnapshot.getUnitPrice().amount())
                .currency(productSnapshot.getUnitPrice().currency().getCurrencyCode())
                .productVersion(productSnapshot.getProductVersion())
                .build();
        applyFlashSale(entity, productSnapshot.getFlashSale());
        return entity;
    }

    static void applyFlashSale(final ProductSnapshotEntity entity, final FlashSale flashSale) {

        if (flashSale == null) {
            entity.applyFlashSale(null, null, null);
            return;
        }

        entity.applyFlashSale(flashSale.quantity().value(), flashSale.startsAt(), flashSale.endsAt());
    }
}
