package com.deveyk.orderflow.orchestrator.domain.checkout.model;

import com.deveyk.orderflow.orchestrator.domain.checkout.exception.CheckoutSagaErrorCode;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SagaStepRecordTest {

    @Test
    @DisplayName("Yön adımdan çıkar: T adımları FORWARD, C adımları COMPENSATION")
    void givenSteps_whenDirection_thenDerivedFromStep() {
        // When / Then
        assertThat(SagaStepRecord.started(CheckoutSagaStep.PAYMENT_AUTHORIZE, NOW).direction()).isEqualTo(SagaDirection.FORWARD);
        assertThat(SagaStepRecord.started(CheckoutSagaStep.PAYMENT_VOID, NOW).direction()).isEqualTo(SagaDirection.COMPENSATION);
    }

    @Test
    @DisplayName("FAILED kaydın hata kodu olmalı; diğerlerinin olamaz")
    void givenFailureCodeMismatch_whenCreate_thenRejected() {
        // When / Then
        assertThatThrownBy(() -> SagaStepRecord.failed(CheckoutSagaStep.STOCK_RESERVE, null, " ", NOW))
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(CheckoutSagaErrorCode.FAILURE_CODE_REQUIRED));
        assertThatThrownBy(() -> new SagaStepRecord(CheckoutSagaStep.STOCK_RESERVE, SagaStepStatus.SUCCEEDED, null, "SAGA_TIMEOUT", NOW))
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(CheckoutSagaErrorCode.FAILURE_CODE_NOT_ALLOWED));
    }

    @Test
    @DisplayName("Adım, durum ve zaman zorunludur")
    void givenMissingField_whenCreate_thenRejected() {
        // When / Then
        assertThatThrownBy(() -> SagaStepRecord.started(CheckoutSagaStep.STOCK_RESERVE, null))
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(CheckoutSagaErrorCode.STEP_RECORD_FIELD_REQUIRED))
                .hasMessageContaining("occurredAt");
    }
}
