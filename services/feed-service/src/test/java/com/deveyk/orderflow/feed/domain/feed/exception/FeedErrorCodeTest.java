package com.deveyk.orderflow.feed.domain.feed.exception;

import com.deveyk.orderflow.shared.testsupport.exception.ErrorCodeAssert;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class FeedErrorCodeTest {

    @Test
    @DisplayName("FeedErrorCode kodları FED öneki, tekil kod ve geçerli mesaj kurallarına uyar")
    void givenFeedErrorCodes_whenAssertValid_thenNoViolations() {
        ErrorCodeAssert.assertValid(FeedErrorCode.class, "FED");
    }
}
