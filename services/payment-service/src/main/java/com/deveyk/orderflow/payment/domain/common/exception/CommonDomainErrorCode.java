package com.deveyk.orderflow.payment.domain.common.exception;

import com.deveyk.orderflow.shared.domain.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;

@Getter
@Accessors(fluent = true)
@RequiredArgsConstructor
public enum CommonDomainErrorCode implements ErrorCode {

    AMOUNT_REQUIRED(
            "PAY_101",
            "AMOUNT_REQUIRED",
            "Amount is required"
    ),
    CURRENCY_REQUIRED(
            "PAY_102",
            "CURRENCY_REQUIRED",
            "Currency is required"
    ),
    AMOUNT_NEGATIVE(
            "PAY_103",
            "AMOUNT_NEGATIVE",
            "Amount cannot be negative: {0}"
    ),
    AMOUNT_SCALE_TOO_LARGE(
            "PAY_104",
            "AMOUNT_SCALE_TOO_LARGE",
            "{0} allows at most {1} decimal places: {2}"
    ),
    CURRENCY_MISMATCH(
            "PAY_105",
            "CURRENCY_MISMATCH",
            "Cannot combine amounts in {0} and {1}"
    );

    private final String code;
    private final String header;
    private final String defaultMessage;
}
