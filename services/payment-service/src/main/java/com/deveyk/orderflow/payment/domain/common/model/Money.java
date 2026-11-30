package com.deveyk.orderflow.payment.domain.common.model;

import com.deveyk.orderflow.payment.domain.common.exception.CommonDomainErrorCode;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;

// order-service ve product-service'teki Money'nin karşılığı: iş kavramları shared'e girmez (01 §3.3 kural 1).
// Farklı para birimleri toplanamaz, çıkarılamaz, karşılaştırılamaz.
public record Money(BigDecimal amount, Currency currency) {

    public Money {

        if (amount == null) {
            throw new DomainValidationException(CommonDomainErrorCode.AMOUNT_REQUIRED);
        }

        if (currency == null) {
            throw new DomainValidationException(CommonDomainErrorCode.CURRENCY_REQUIRED);
        }

        if (amount.signum() < 0) {
            throw new DomainValidationException(CommonDomainErrorCode.AMOUNT_NEGATIVE, amount.toPlainString());
        }

        final int fractionDigits = Math.max(currency.getDefaultFractionDigits(), 0);
        if (amount.stripTrailingZeros().scale() > fractionDigits) {
            throw new DomainValidationException(CommonDomainErrorCode.AMOUNT_SCALE_TOO_LARGE, currency.getCurrencyCode(), String.valueOf(fractionDigits), amount.toPlainString());
        }

        amount = amount.setScale(fractionDigits, RoundingMode.UNNECESSARY);
    }

    public static Money zero(final Currency currency) {
        return new Money(BigDecimal.ZERO, currency);
    }

    public Money plus(final Money other) {
        requireSameCurrency(other);
        return new Money(amount.add(other.amount), currency);
    }

    // Sonuç negatifse AMOUNT_NEGATIVE: çağıran önce isAtLeast ile kontrol eder.
    public Money minus(final Money other) {
        requireSameCurrency(other);
        return new Money(amount.subtract(other.amount), currency);
    }

    public boolean isAtLeast(final Money other) {
        requireSameCurrency(other);
        return amount.compareTo(other.amount) >= 0;
    }

    public boolean isPositive() {
        return amount.signum() > 0;
    }

    private void requireSameCurrency(final Money other) {
        if (!currency.equals(other.currency)) {
            throw new DomainValidationException(CommonDomainErrorCode.CURRENCY_MISMATCH, currency.getCurrencyCode(), other.currency.getCurrencyCode());
        }
    }
}
