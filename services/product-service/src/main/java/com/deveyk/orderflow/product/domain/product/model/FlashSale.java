package com.deveyk.orderflow.product.domain.product.model;

import com.deveyk.orderflow.product.domain.common.model.Quantity;
import com.deveyk.orderflow.product.domain.product.exception.ProductErrorCode;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

// Flash sale (09 §6): startsAt ile endsAt arasında en fazla quantity adet satılır. Kapıyı order-service tutar; burada
// sadece tanım. Zamanlar milisaniyeye kırpılır: veritabanı (mikrosaniye) ve event'teki değer aynı olsun, order-service'te
// startsAt kapının key'ine girer.
public record FlashSale(Quantity quantity, Instant startsAt, Instant endsAt) {

    public FlashSale {

        if (quantity == null || !quantity.isPositive()) {
            throw new DomainValidationException(ProductErrorCode.FLASH_SALE_QUANTITY_INVALID, String.valueOf(quantity));
        }

        if (startsAt == null || endsAt == null) {
            throw new DomainValidationException(ProductErrorCode.FLASH_SALE_PERIOD_INVALID, String.valueOf(startsAt), String.valueOf(endsAt));
        }

        startsAt = startsAt.truncatedTo(ChronoUnit.MILLIS);
        endsAt = endsAt.truncatedTo(ChronoUnit.MILLIS);

        if (!endsAt.isAfter(startsAt)) {
            throw new DomainValidationException(ProductErrorCode.FLASH_SALE_PERIOD_INVALID, String.valueOf(startsAt), String.valueOf(endsAt));
        }
    }
}
