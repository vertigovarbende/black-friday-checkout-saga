package com.deveyk.orderflow.product.domain.product.exception;

import com.deveyk.orderflow.product.domain.common.model.ProductId;
import com.deveyk.orderflow.product.domain.common.model.Quantity;
import com.deveyk.orderflow.shared.domain.exception.OrderflowBusinessRuleException;

import java.io.Serial;

// Flash sale'de satılacak miktar kullanılabilir stoktan fazla olamaz: kapı stoktan fazlasını açarsa ön filtre olmaktan çıkar.
public final class FlashSaleExceedsAvailableException extends OrderflowBusinessRuleException {

    @Serial
    private static final long serialVersionUID = 1L;

    public FlashSaleExceedsAvailableException(final ProductId productId, final Quantity available, final Quantity requested) {
        super(ProductErrorCode.FLASH_SALE_EXCEEDS_AVAILABLE, productId.value().toString(), String.valueOf(available.value()), String.valueOf(requested.value()));
    }
}
