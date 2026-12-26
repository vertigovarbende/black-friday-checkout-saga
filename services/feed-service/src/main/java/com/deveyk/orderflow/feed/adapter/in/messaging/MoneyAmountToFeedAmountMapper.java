package com.deveyk.orderflow.feed.adapter.in.messaging;

import com.deveyk.orderflow.feed.domain.feed.model.FeedAmount;
import com.deveyk.orderflow.shared.messaging.contract.MoneyAmount;
import com.deveyk.orderflow.shared.messaging.exception.InvalidEventException;
import com.deveyk.orderflow.shared.messaging.exception.MessagingErrorCode;

import java.math.BigDecimal;
import java.util.Currency;

// Eksik alan MSG_002, okunamayan tutar ya da para birimi MSG_003 (event-catalog.md §3).
final class MoneyAmountToFeedAmountMapper {

    private MoneyAmountToFeedAmountMapper() {
    }

    static FeedAmount toFeedAmount(final MoneyAmount money, final String field) {

        if (money == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, field);
        }

        if (money.amount() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, field + ".amount");
        }

        if (money.currency() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, field + ".currency");
        }

        return new FeedAmount(toValue(money, field), toCurrency(money, field));
    }

    private static BigDecimal toValue(final MoneyAmount money, final String field) {
        try {
            return new BigDecimal(money.amount());
        } catch (final NumberFormatException e) {
            throw new InvalidEventException(MessagingErrorCode.INVALID_EVENT_FIELD, e, field + ".amount", money.amount());
        }
    }

    private static Currency toCurrency(final MoneyAmount money, final String field) {
        try {
            return Currency.getInstance(money.currency());
        } catch (final IllegalArgumentException e) {
            throw new InvalidEventException(MessagingErrorCode.INVALID_EVENT_FIELD, e, field + ".currency", money.currency());
        }
    }
}
