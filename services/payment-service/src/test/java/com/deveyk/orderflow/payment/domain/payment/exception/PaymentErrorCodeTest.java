package com.deveyk.orderflow.payment.domain.payment.exception;

import com.deveyk.orderflow.payment.domain.common.exception.CommonDomainErrorCode;
import com.deveyk.orderflow.payment.domain.wallet.exception.WalletErrorCode;
import com.deveyk.orderflow.shared.domain.exception.ErrorCode;
import com.deveyk.orderflow.shared.testsupport.exception.ErrorCodeAssert;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class PaymentErrorCodeTest {

    @Test
    @DisplayName("PaymentErrorCode kodları PAY öneki, tekil kod ve geçerli mesaj kurallarına uyar")
    void givenPaymentErrorCodes_whenAssertValid_thenNoViolations() {
        ErrorCodeAssert.assertValid(PaymentErrorCode.class, "PAY");
    }

    @Test
    @DisplayName("WalletErrorCode kodları PAY öneki, tekil kod ve geçerli mesaj kurallarına uyar")
    void givenWalletErrorCodes_whenAssertValid_thenNoViolations() {
        ErrorCodeAssert.assertValid(WalletErrorCode.class, "PAY");
    }

    @Test
    @DisplayName("CommonDomainErrorCode kodları PAY öneki, tekil kod ve geçerli mesaj kurallarına uyar")
    void givenCommonDomainErrorCodes_whenAssertValid_thenNoViolations() {
        ErrorCodeAssert.assertValid(CommonDomainErrorCode.class, "PAY");
    }

    @Test
    @DisplayName("Servisteki bütün error code enum'ları arasında kodlar tekildir")
    void givenAllPaymentServiceErrorCodes_whenCollectCodes_thenNoDuplicates() {
        // When
        final Stream<ErrorCode> all = Stream.<ErrorCode[]>of(PaymentErrorCode.values(), WalletErrorCode.values(),
                        CommonDomainErrorCode.values())
                .flatMap(Arrays::stream);

        // Then
        assertThat(all.map(ErrorCode::code).toList()).doesNotHaveDuplicates();
    }
}
