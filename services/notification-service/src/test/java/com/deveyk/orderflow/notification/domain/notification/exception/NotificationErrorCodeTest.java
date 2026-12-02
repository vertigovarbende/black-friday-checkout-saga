package com.deveyk.orderflow.notification.domain.notification.exception;

import com.deveyk.orderflow.shared.testsupport.exception.ErrorCodeAssert;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class NotificationErrorCodeTest {

    @Test
    @DisplayName("NotificationErrorCode kodları NTF öneki, tekil kod ve geçerli mesaj kurallarına uyar")
    void givenNotificationErrorCodes_whenAssertValid_thenNoViolations() {
        ErrorCodeAssert.assertValid(NotificationErrorCode.class, "NTF");
    }
}
