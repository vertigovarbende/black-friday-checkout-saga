package com.deveyk.orderflow.order.domain.order.exception;

import com.deveyk.orderflow.order.domain.common.model.ProductId;
import com.deveyk.orderflow.shared.domain.exception.OrderflowBusinessRuleException;

import java.io.Serial;
import java.util.List;
import java.util.stream.Collectors;

// Flash sale'in stok kapısı istenen adede yetmedi (09 §6): sipariş oluşmaz, saga başlamaz.
public final class FlashSaleSoldOutException extends OrderflowBusinessRuleException {

    @Serial
    private static final long serialVersionUID = 1L;

    public FlashSaleSoldOutException(final List<ProductId> productIds) {
        super(OrderErrorCode.FLASH_SALE_SOLD_OUT, productIds.stream().map(productId -> productId.value().toString()).collect(Collectors.joining(", ")));
    }
}
