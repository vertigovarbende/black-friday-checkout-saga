package com.deveyk.orderflow.feed.domain.feed.model;

import com.deveyk.orderflow.feed.domain.feed.exception.FeedErrorCode;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;

import java.math.BigDecimal;
import java.util.Currency;

// Panelde gösterilen tutar. Hesap yapılmaz; sadece taşınır.
public record FeedAmount(BigDecimal value, Currency currency) {

    public FeedAmount {

        if (value == null || value.signum() < 0) {
            throw new DomainValidationException(FeedErrorCode.AMOUNT_VALUE_INVALID);
        }

        if (currency == null) {
            throw new DomainValidationException(FeedErrorCode.CURRENCY_REQUIRED);
        }

    }
}
