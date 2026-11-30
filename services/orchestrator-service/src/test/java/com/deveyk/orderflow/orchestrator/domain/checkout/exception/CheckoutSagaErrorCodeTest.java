package com.deveyk.orderflow.orchestrator.domain.checkout.exception;

import com.deveyk.orderflow.orchestrator.domain.common.exception.CommonDomainErrorCode;
import com.deveyk.orderflow.shared.domain.exception.ErrorCode;
import com.deveyk.orderflow.shared.testsupport.exception.ErrorCodeAssert;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class CheckoutSagaErrorCodeTest {

    @Test
    @DisplayName("CheckoutSagaErrorCode kodları ORC öneki, tekil kod ve geçerli mesaj kurallarına uyar")
    void givenCheckoutSagaErrorCodes_whenAssertValid_thenNoViolations() {
        ErrorCodeAssert.assertValid(CheckoutSagaErrorCode.class, "ORC");
    }

    @Test
    @DisplayName("CommonDomainErrorCode kodları ORC öneki, tekil kod ve geçerli mesaj kurallarına uyar")
    void givenCommonDomainErrorCodes_whenAssertValid_thenNoViolations() {
        ErrorCodeAssert.assertValid(CommonDomainErrorCode.class, "ORC");
    }

    @Test
    @DisplayName("Servisteki bütün error code enum'ları arasında kodlar tekildir")
    void givenAllOrchestratorErrorCodes_whenCollectCodes_thenNoDuplicates() {
        // When
        final Stream<ErrorCode> all = Stream.<ErrorCode[]>of(CheckoutSagaErrorCode.values(), CommonDomainErrorCode.values())
                .flatMap(Arrays::stream);

        // Then
        assertThat(all.map(ErrorCode::code).toList()).doesNotHaveDuplicates();
    }
}
