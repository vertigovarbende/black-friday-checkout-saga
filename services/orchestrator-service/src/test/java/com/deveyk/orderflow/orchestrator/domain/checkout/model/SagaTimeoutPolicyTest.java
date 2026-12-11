package com.deveyk.orderflow.orchestrator.domain.checkout.model;

import com.deveyk.orderflow.orchestrator.domain.checkout.exception.CheckoutSagaErrorCode;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SagaTimeoutPolicyTest {

    @Test
    @DisplayName("Süre komutun gönderildiği andan sayılır")
    void givenPolicy_whenDeadlineFrom_thenNowPlusStepTimeout() {
        // When / Then
        assertThat(new SagaTimeoutPolicy(Duration.ofSeconds(30), 5).deadlineFrom(NOW)).isEqualTo(NOW.plusSeconds(30));
    }

    @Test
    @DisplayName("Süre pozitif, deneme sınırı en az 1 olmalı")
    void givenInvalidValues_whenCreate_thenRejected() {
        // When / Then
        assertThatThrownBy(() -> new SagaTimeoutPolicy(Duration.ZERO, 5))
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(CheckoutSagaErrorCode.STEP_TIMEOUT_MUST_BE_POSITIVE));
        assertThatThrownBy(() -> new SagaTimeoutPolicy(Duration.ofSeconds(30), 0))
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(CheckoutSagaErrorCode.MAX_STEP_ATTEMPTS_MUST_BE_POSITIVE));
    }
}
