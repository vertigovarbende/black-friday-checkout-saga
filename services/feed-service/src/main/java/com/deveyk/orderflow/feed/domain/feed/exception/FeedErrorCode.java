package com.deveyk.orderflow.feed.domain.feed.exception;

import com.deveyk.orderflow.shared.domain.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;

@Getter
@Accessors(fluent = true)
@RequiredArgsConstructor
public enum FeedErrorCode implements ErrorCode {

    EVENT_ID_REQUIRED(
            "FED_001",
            "EVENT_ID_REQUIRED",
            "Event id is required"
    ),
    EVENT_TYPE_REQUIRED(
            "FED_002",
            "EVENT_TYPE_REQUIRED",
            "Event type is required"
    ),
    ORDER_REQUIRED(
            "FED_003",
            "ORDER_REQUIRED",
            "Order is required"
    ),
    TIMESTAMP_REQUIRED(
            "FED_004",
            "TIMESTAMP_REQUIRED",
            "Timestamp is required"
    ),
    AMOUNT_REQUIRED(
            "FED_005",
            "AMOUNT_REQUIRED",
            "A {0} feed event must have an amount"
    ),
    AMOUNT_NOT_ALLOWED(
            "FED_006",
            "AMOUNT_NOT_ALLOWED",
            "A {0} feed event cannot have an amount"
    ),
    REASON_REQUIRED(
            "FED_007",
            "REASON_REQUIRED",
            "A {0} feed event must have a reason"
    ),
    REASON_NOT_ALLOWED(
            "FED_008",
            "REASON_NOT_ALLOWED",
            "A {0} feed event cannot have a reason"
    ),
    AMOUNT_VALUE_INVALID(
            "FED_009",
            "AMOUNT_VALUE_INVALID",
            "Amount must be zero or positive"
    ),
    CURRENCY_REQUIRED(
            "FED_010",
            "CURRENCY_REQUIRED",
            "Currency is required"
    ),
    ENTRY_ID_REQUIRED(
            "FED_011",
            "ENTRY_ID_REQUIRED",
            "Feed entry id is required"
    ),
    EVENT_REQUIRED(
            "FED_012",
            "EVENT_REQUIRED",
            "Feed event is required"
    ),
    ENTRY_ID_INVALID(
            "FED_013",
            "ENTRY_ID_INVALID",
            "Feed entry id {0} is not a stream id (<ms>-<seq>)"
    );

    private final String code;
    private final String header;
    private final String defaultMessage;
}
