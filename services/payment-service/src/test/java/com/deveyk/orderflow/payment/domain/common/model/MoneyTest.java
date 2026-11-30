package com.deveyk.orderflow.payment.domain.common.model;

import com.deveyk.orderflow.payment.domain.common.exception.CommonDomainErrorCode;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Currency;

import static com.deveyk.orderflow.payment.testsupport.PaymentValidTestData.TRY;
import static com.deveyk.orderflow.payment.testsupport.PaymentValidTestData.tryAmount;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MoneyTest {

    @Test
    @DisplayName("Tutar para biriminin ölçeğine getirilir: 514.8 ile 514.80 eşittir")
    void givenDifferentScales_whenCreate_thenEqual() {
        // When / Then
        assertThat(new Money(new BigDecimal("514.8"), TRY)).isEqualTo(tryAmount("514.80"));
    }

    @Test
    @DisplayName("Toplama, çıkarma ve karşılaştırma aynı para biriminde çalışır")
    void givenSameCurrency_whenPlusMinusCompare_thenCalculated() {
        // When / Then
        assertThat(tryAmount("100.00").plus(tryAmount("0.50"))).isEqualTo(tryAmount("100.50"));
        assertThat(tryAmount("100.00").minus(tryAmount("0.50"))).isEqualTo(tryAmount("99.50"));
        assertThat(tryAmount("100.00").isAtLeast(tryAmount("100.00"))).isTrue();
        assertThat(tryAmount("99.99").isAtLeast(tryAmount("100.00"))).isFalse();
    }

    @Test
    @DisplayName("Farklı para birimleri karşılaştırılamaz: CURRENCY_MISMATCH")
    void givenDifferentCurrencies_whenCompare_thenCurrencyMismatch() {
        // Given
        final Money euros = new Money(BigDecimal.TEN, Currency.getInstance("EUR"));

        // When / Then
        assertThatThrownBy(() -> tryAmount("10.00").isAtLeast(euros))
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(CommonDomainErrorCode.CURRENCY_MISMATCH));
    }

    @Test
    @DisplayName("Sonucu negatif olan çıkarma reddedilir")
    void givenLargerSubtrahend_whenMinus_thenAmountNegative() {
        // When / Then
        assertThatThrownBy(() -> tryAmount("1.00").minus(tryAmount("2.00")))
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(CommonDomainErrorCode.AMOUNT_NEGATIVE));
    }

    @Test
    @DisplayName("Para biriminin izin verdiğinden fazla ondalık reddedilir")
    void givenTooManyDecimals_whenCreate_thenRejected() {
        // When / Then
        assertThatThrownBy(() -> tryAmount("514.801"))
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(CommonDomainErrorCode.AMOUNT_SCALE_TOO_LARGE));
    }
}
