package com.deveyk.orderflow.orchestrator.domain.common.model;

import com.deveyk.orderflow.orchestrator.domain.common.exception.CommonDomainErrorCode;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData.TRY;
import static com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData.tryAmount;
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
    @DisplayName("Negatif tutar ve para biriminin izin verdiğinden fazla ondalık reddedilir")
    void givenInvalidAmount_whenCreate_thenRejected() {
        // When / Then
        assertThatThrownBy(() -> tryAmount("-1.00"))
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(CommonDomainErrorCode.AMOUNT_NEGATIVE));
        assertThatThrownBy(() -> tryAmount("514.801"))
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(CommonDomainErrorCode.AMOUNT_SCALE_TOO_LARGE));
    }

    @Test
    @DisplayName("Sıfır pozitif değildir")
    void givenZero_whenIsPositive_thenFalse() {
        // When / Then
        assertThat(tryAmount("0.00").isPositive()).isFalse();
        assertThat(tryAmount("0.01").isPositive()).isTrue();
    }
}
