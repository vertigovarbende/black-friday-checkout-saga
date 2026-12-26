package com.deveyk.orderflow.feed.domain.feed.model;

import com.deveyk.orderflow.feed.domain.feed.exception.FeedErrorCode;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record FeedEntryId(String value) {

    private static final Pattern FORMAT = Pattern.compile("(\\d{1,20})-(\\d{1,20})");

    public FeedEntryId {

        if (value == null || value.isBlank()) {
            throw new DomainValidationException(FeedErrorCode.ENTRY_ID_REQUIRED);
        }

        if (!isValid(value)) {
            throw new DomainValidationException(FeedErrorCode.ENTRY_ID_INVALID, value);
        }

    }

    public static boolean isValid(final String value) {

        if (value == null) {
            return false;
        }

        final Matcher matcher = FORMAT.matcher(value);

        if (!matcher.matches()) {
            return false;
        }

        try {
            Long.parseUnsignedLong(matcher.group(1));
            Long.parseUnsignedLong(matcher.group(2));
            return true;
        } catch (final NumberFormatException e) {
            return false;
        }
    }

    // Metin değil sayı sırası: 10-0, 9-0'dan sonradır.
    public boolean isAfter(final FeedEntryId other) {

        final int byTime = Long.compareUnsigned(millis(), other.millis());

        if (byTime != 0) {
            return byTime > 0;
        }

        return Long.compareUnsigned(sequence(), other.sequence()) > 0;
    }

    private long millis() {
        return Long.parseUnsignedLong(value.substring(0, value.indexOf('-')));
    }

    private long sequence() {
        return Long.parseUnsignedLong(value.substring(value.indexOf('-') + 1));
    }
}
