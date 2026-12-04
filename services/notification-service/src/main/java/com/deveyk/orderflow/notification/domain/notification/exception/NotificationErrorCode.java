package com.deveyk.orderflow.notification.domain.notification.exception;

import com.deveyk.orderflow.shared.domain.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;

@Getter
@Accessors(fluent = true)
@RequiredArgsConstructor
public enum NotificationErrorCode implements ErrorCode {

    NOTIFICATION_ID_REQUIRED(
            "NTF_001",
            "NOTIFICATION_ID_REQUIRED",
            "Notification id is required"
    ),
    ORDER_REQUIRED(
            "NTF_002",
            "ORDER_REQUIRED",
            "Order is required"
    ),
    CUSTOMER_REQUIRED(
            "NTF_003",
            "CUSTOMER_REQUIRED",
            "Customer is required"
    ),
    NOTIFICATION_TYPE_REQUIRED(
            "NTF_004",
            "NOTIFICATION_TYPE_REQUIRED",
            "Notification type is required"
    ),
    CANCELLATION_REASON_REQUIRED(
            "NTF_005",
            "CANCELLATION_REASON_REQUIRED",
            "A cancellation notification must have a cancellation reason"
    ),
    CANCELLATION_REASON_NOT_ALLOWED(
            "NTF_006",
            "CANCELLATION_REASON_NOT_ALLOWED",
            "A {0} notification cannot have a cancellation reason"
    ),
    TIMESTAMP_REQUIRED(
            "NTF_007",
            "TIMESTAMP_REQUIRED",
            "Timestamp is required"
    ),
    REJECTION_REASON_REQUIRED(
            "NTF_008",
            "REJECTION_REASON_REQUIRED",
            "A cancel rejection notification must have a rejection reason"
    ),
    REJECTION_REASON_NOT_ALLOWED(
            "NTF_009",
            "REJECTION_REASON_NOT_ALLOWED",
            "A {0} notification cannot have a rejection reason"
    );

    private final String code;
    private final String header;
    private final String defaultMessage;
}
