package com.deveyk.orderflow.orchestrator.domain.checkout.model;

import com.deveyk.orderflow.orchestrator.domain.checkout.exception.CheckoutSagaErrorCode;
import com.deveyk.orderflow.orchestrator.domain.common.model.Money;
import com.deveyk.orderflow.orchestrator.domain.common.model.ProductId;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;

// order.created'ın bir satırı; saga saklamaz, T2'de stock.reserve.requested'a olduğu gibi geçer (checkout-saga.md §1).
// Fiyatın ve stoğun kontrolü product-service'te.
public record CheckoutLine(ProductId productId, int quantity, Money unitPrice) {

    public CheckoutLine {

        if (productId == null) {
            throw new DomainValidationException(CheckoutSagaErrorCode.LINE_PRODUCT_REQUIRED);
        }

        if (quantity < 1) {
            throw new DomainValidationException(CheckoutSagaErrorCode.LINE_QUANTITY_MUST_BE_POSITIVE, String.valueOf(quantity));
        }

        if (unitPrice == null) {
            throw new DomainValidationException(CheckoutSagaErrorCode.LINE_UNIT_PRICE_REQUIRED);
        }
    }
}
