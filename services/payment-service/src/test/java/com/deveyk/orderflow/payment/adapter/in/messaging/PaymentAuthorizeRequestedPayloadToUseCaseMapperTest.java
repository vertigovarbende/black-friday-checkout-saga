package com.deveyk.orderflow.payment.adapter.in.messaging;

import com.deveyk.orderflow.payment.testsupport.builder.PaymentAuthorizeRequestedEventBuilder;
import com.deveyk.orderflow.shared.messaging.contract.MoneyAmount;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentAuthorizeRequestedPayload;
import com.deveyk.orderflow.shared.messaging.exception.InvalidEventException;
import com.deveyk.orderflow.shared.messaging.exception.MessagingErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaymentAuthorizeRequestedPayloadToUseCaseMapperTest {

    @Test
    @DisplayName("customerId alanı olmayan komut MSG_002 olur (retry'sız DLT)")
    void givenNoCustomer_whenToUseCase_thenFieldMissing() {
        // Given
        final PaymentAuthorizeRequestedPayload payload = new PaymentAuthorizeRequestedEventBuilder()
                .withValidValues()
                .withCustomerId(null)
                .build()
                .payload();

        // When / Then
        assertThatThrownBy(() -> PaymentAuthorizeRequestedPayloadToUseCaseMapper.toUseCase(payload))
                .isInstanceOfSatisfying(InvalidEventException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(MessagingErrorCode.EVENT_FIELD_MISSING))
                .hasMessageContaining("payload.customerId");
    }

    @Test
    @DisplayName("Tutarı olmayan komut MSG_002 olur")
    void givenNoAmount_whenToUseCase_thenFieldMissing() {
        // Given
        final PaymentAuthorizeRequestedPayload payload = new PaymentAuthorizeRequestedEventBuilder()
                .withValidValues()
                .withAmount(null)
                .build()
                .payload();

        // When / Then
        assertThatThrownBy(() -> PaymentAuthorizeRequestedPayloadToUseCaseMapper.toUseCase(payload))
                .isInstanceOfSatisfying(InvalidEventException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(MessagingErrorCode.EVENT_FIELD_MISSING))
                .hasMessageContaining("payload.amount");
    }

    @ParameterizedTest(name = "amount={0}, currency={1}")
    @CsvSource({"abc, TRY", "514.80, XYZ"})
    @DisplayName("Sayı olmayan tutar ya da ISO olmayan para birimi MSG_003 olur")
    void givenUnparsableAmount_whenToUseCase_thenInvalidField(final String amount, final String currency) {
        // Given
        final PaymentAuthorizeRequestedPayload payload = new PaymentAuthorizeRequestedEventBuilder()
                .withValidValues()
                .withAmount(new MoneyAmount(amount, currency))
                .build()
                .payload();

        // When / Then
        assertThatThrownBy(() -> PaymentAuthorizeRequestedPayloadToUseCaseMapper.toUseCase(payload))
                .isInstanceOfSatisfying(InvalidEventException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(MessagingErrorCode.INVALID_EVENT_FIELD));
    }
}
