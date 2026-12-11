package com.deveyk.orderflow.orchestrator.domain.checkout.exception;

import com.deveyk.orderflow.shared.domain.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;

@Getter
@Accessors(fluent = true)
@RequiredArgsConstructor
public enum CheckoutSagaErrorCode implements ErrorCode {

    SAGA_NOT_FOUND(
            "ORC_001",
            "SAGA_NOT_FOUND",
            "Checkout saga not found for order {0}"
    ),
    INVALID_SAGA_STATE(
            "ORC_002",
            "INVALID_SAGA_STATE",
            "Checkout saga of order {0} ({1} at step {2}) cannot accept a reply to {3}"
    ),
    SAGA_ID_REQUIRED(
            "ORC_003",
            "SAGA_ID_REQUIRED",
            "Order id of the checkout saga is required"
    ),
    CUSTOMER_REQUIRED(
            "ORC_004",
            "CUSTOMER_REQUIRED",
            "Customer of the checkout saga is required"
    ),
    TOTAL_AMOUNT_REQUIRED(
            "ORC_005",
            "TOTAL_AMOUNT_REQUIRED",
            "Total amount of the checkout saga is required"
    ),
    TOTAL_AMOUNT_MUST_BE_POSITIVE(
            "ORC_006",
            "TOTAL_AMOUNT_MUST_BE_POSITIVE",
            "Total amount of the checkout saga must be greater than zero"
    ),
    SAGA_STATUS_REQUIRED(
            "ORC_007",
            "SAGA_STATUS_REQUIRED",
            "Checkout saga status is required"
    ),
    STEP_NOT_ALLOWED(
            "ORC_008",
            "STEP_NOT_ALLOWED",
            "A {0} checkout saga cannot wait at step {1}"
    ),
    CANCELLATION_REASON_REQUIRED(
            "ORC_009",
            "CANCELLATION_REASON_REQUIRED",
            "A {0} checkout saga needs a cancellation reason"
    ),
    CANCELLATION_REASON_NOT_ALLOWED(
            "ORC_010",
            "CANCELLATION_REASON_NOT_ALLOWED",
            "A {0} checkout saga cannot have a cancellation reason"
    ),
    STEP_DEADLINE_NOT_ALLOWED(
            "ORC_011",
            "STEP_DEADLINE_NOT_ALLOWED",
            "A {0} checkout saga cannot have a step deadline"
    ),
    STEP_ATTEMPTS_NEGATIVE(
            "ORC_012",
            "STEP_ATTEMPTS_NEGATIVE",
            "Step attempts cannot be negative: {0}"
    ),
    HISTORY_REQUIRED(
            "ORC_013",
            "HISTORY_REQUIRED",
            "Step history of the checkout saga is required"
    ),
    TIMESTAMP_REQUIRED(
            "ORC_014",
            "TIMESTAMP_REQUIRED",
            "Timestamp is required"
    ),
    MESSAGE_ID_REQUIRED(
            "ORC_015",
            "MESSAGE_ID_REQUIRED",
            "Id of the message that moves the checkout saga is required"
    ),
    REPLY_REASON_REQUIRED(
            "ORC_016",
            "REPLY_REASON_REQUIRED",
            "{0} needs a reason"
    ),
    STEP_RECORD_FIELD_REQUIRED(
            "ORC_017",
            "STEP_RECORD_FIELD_REQUIRED",
            "Saga step record field {0} is required"
    ),
    FAILURE_CODE_REQUIRED(
            "ORC_018",
            "FAILURE_CODE_REQUIRED",
            "A failed record of step {0} needs a failure code"
    ),
    FAILURE_CODE_NOT_ALLOWED(
            "ORC_019",
            "FAILURE_CODE_NOT_ALLOWED",
            "A {0} step record cannot have a failure code"
    ),
    TIMEOUT_POLICY_REQUIRED(
            "ORC_020",
            "TIMEOUT_POLICY_REQUIRED",
            "Saga timeout policy is required"
    ),
    STEP_TIMEOUT_MUST_BE_POSITIVE(
            "ORC_021",
            "STEP_TIMEOUT_MUST_BE_POSITIVE",
            "Saga step timeout must be positive: {0}"
    ),
    MAX_STEP_ATTEMPTS_MUST_BE_POSITIVE(
            "ORC_022",
            "MAX_STEP_ATTEMPTS_MUST_BE_POSITIVE",
            "Maximum step attempts must be at least 1: {0}"
    ),
    CHECKOUT_LINES_REQUIRED(
            "ORC_023",
            "CHECKOUT_LINES_REQUIRED",
            "A checkout needs at least one line"
    ),
    LINE_PRODUCT_REQUIRED(
            "ORC_024",
            "LINE_PRODUCT_REQUIRED",
            "Product of the checkout line is required"
    ),
    LINE_QUANTITY_MUST_BE_POSITIVE(
            "ORC_025",
            "LINE_QUANTITY_MUST_BE_POSITIVE",
            "Quantity of the checkout line must be at least 1: {0}"
    ),
    LINE_UNIT_PRICE_REQUIRED(
            "ORC_026",
            "LINE_UNIT_PRICE_REQUIRED",
            "Unit price of the checkout line is required"
    ),
    DUE_SAGA_LIMIT_MUST_BE_POSITIVE(
            "ORC_027",
            "DUE_SAGA_LIMIT_MUST_BE_POSITIVE",
            "Limit of due checkout sagas must be at least 1: {0}"
    ),
    CANCEL_REQUEST_NOT_ALLOWED(
            "ORC_028",
            "CANCEL_REQUEST_NOT_ALLOWED",
            "A checkout saga in {0} at step {1} cannot carry an accepted cancel request"
    );

    private final String code;
    private final String header;
    private final String defaultMessage;
}
