package com.deveyk.orderflow.payment.domain.payment.exception;

import com.deveyk.orderflow.shared.domain.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;

@Getter
@Accessors(fluent = true)
@RequiredArgsConstructor
public enum PaymentErrorCode implements ErrorCode {

    PAYMENT_NOT_FOUND(
            "PAY_001",
            "PAYMENT_NOT_FOUND",
            "Payment not found for order {0}"
    ),
    INVALID_PAYMENT_STATE(
            "PAY_002",
            "INVALID_PAYMENT_STATE",
            "Payment of order {0} cannot move from {1} to {2}"
    ),
    PAYMENT_ID_REQUIRED(
            "PAY_003",
            "PAYMENT_ID_REQUIRED",
            "Order id of the payment is required"
    ),
    PAYMENT_STATUS_REQUIRED(
            "PAY_004",
            "PAYMENT_STATUS_REQUIRED",
            "Payment status is required"
    ),
    CUSTOMER_REQUIRED(
            "PAY_005",
            "CUSTOMER_REQUIRED",
            "Customer of the payment is required"
    ),
    PAYMENT_AMOUNT_REQUIRED(
            "PAY_006",
            "PAYMENT_AMOUNT_REQUIRED",
            "Amount of the payment is required"
    ),
    PAYMENT_AMOUNT_MUST_BE_POSITIVE(
            "PAY_007",
            "PAYMENT_AMOUNT_MUST_BE_POSITIVE",
            "Amount of the payment must be greater than zero"
    ),
    CLOSING_RECORD_MISMATCH(
            "PAY_008",
            "CLOSING_RECORD_MISMATCH",
            "Only a VOIDED closing record has neither customer nor amount; got {0}"
    ),
    DECLINE_REASON_REQUIRED(
            "PAY_009",
            "DECLINE_REASON_REQUIRED",
            "A declined payment needs a decline reason"
    ),
    DECLINE_REASON_NOT_ALLOWED(
            "PAY_010",
            "DECLINE_REASON_NOT_ALLOWED",
            "A {0} payment cannot have a decline reason"
    ),
    TIMESTAMP_REQUIRED(
            "PAY_011",
            "TIMESTAMP_REQUIRED",
            "Timestamp is required"
    ),
    WALLET_REQUIRED(
            "PAY_012",
            "WALLET_REQUIRED",
            "Wallet of customer {0} is required to change the hold of order {1}"
    ),
    WALLET_OWNER_MISMATCH(
            "PAY_013",
            "WALLET_OWNER_MISMATCH",
            "Wallet {0} does not belong to customer {1}"
    );

    private final String code;
    private final String header;
    private final String defaultMessage;
}
