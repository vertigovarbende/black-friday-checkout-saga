package com.deveyk.orderflow.product.application.product.usecase;

import com.deveyk.orderflow.product.domain.common.model.ProductId;
import com.deveyk.orderflow.product.domain.common.model.Quantity;
import com.deveyk.orderflow.product.domain.product.exception.ProductErrorCode;
import com.deveyk.orderflow.shared.application.UseCase;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;

import java.time.Instant;

// Satış şimdi başlar, endsAt'te biter; miktar ve sürenin kuralı FlashSale'de.
public record StartFlashSaleUseCase(ProductId productId, Quantity quantity, Instant endsAt) implements UseCase {

    public StartFlashSaleUseCase {

        if (productId == null) {
            throw new DomainValidationException(ProductErrorCode.PRODUCT_ID_REQUIRED);
        }

    }
}
