package com.deveyk.orderflow.orchestrator.adapter.in.web.mapper;

import com.deveyk.orderflow.orchestrator.adapter.in.web.response.CheckoutSagaResponse;
import com.deveyk.orderflow.orchestrator.adapter.in.web.response.SagaStepResponse;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSagaStep;
import com.deveyk.orderflow.orchestrator.testsupport.CheckoutSagaScenarios;
import com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData.NOW;
import static com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData.STEP_TIMEOUT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class CheckoutSagaToResponseMapperTest {

    private static final UUID MESSAGE_ID = UUID.fromString("0198a1b2-0000-7000-8000-00000000e401");

    @Test
    @DisplayName("Yoldaki saga cevaba çevrilir: adım, süre, iptal işareti; geçmiş sırasıyla ve etiketleriyle")
    void givenRunningSagaWithCancelRequest_whenToResponse_thenStateAndHistoryMapped() {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.at(CheckoutSagaStep.PAYMENT_AUTHORIZE);
        saga.onCancelRequested(MESSAGE_ID, NOW);

        // When
        final CheckoutSagaResponse response = CheckoutSagaToResponseMapper.toCheckoutSagaResponse(saga);

        // Then
        assertThat(response.orderId()).isEqualTo(OrchestratorValidTestData.Order.ID);
        assertThat(response.customerId()).isEqualTo(OrchestratorValidTestData.Customer.ID);
        assertThat(response.totalAmount().amount()).isEqualTo("514.80");
        assertThat(response.totalAmount().currency()).isEqualTo("TRY");
        assertThat(response.status()).isEqualTo("RUNNING");
        assertThat(response.currentStep()).isEqualTo("PAYMENT_AUTHORIZE");
        assertThat(response.cancelRequested()).isTrue();
        assertThat(response.cancellationReason()).isNull();
        assertThat(response.stepDeadline()).isEqualTo(NOW.plus(STEP_TIMEOUT));
        assertThat(response.stepAttempts()).isEqualTo(1);
        assertThat(response.history())
                .extracting(SagaStepResponse::step, SagaStepResponse::label, SagaStepResponse::status)
                .containsExactly(
                        tuple("ORDER_CREATED", "T1", "SUCCEEDED"),
                        tuple("STOCK_RESERVE", "T2", "STARTED"),
                        tuple("STOCK_RESERVE", "T2", "SUCCEEDED"),
                        tuple("PAYMENT_AUTHORIZE", "T3", "STARTED"),
                        tuple("CANCEL_REQUEST", "CR", "SUCCEEDED"));
        assertThat(response.history().getLast().messageId()).isEqualTo(MESSAGE_ID);
    }

    @Test
    @DisplayName("İptal edilmiş saga'da adım ve süre yok, iptal sebebi var; ret satırı failureCode taşır")
    void givenCancelledSaga_whenToResponse_thenNoStepAndReasonMapped() {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.cancelled();

        // When
        final CheckoutSagaResponse response = CheckoutSagaToResponseMapper.toCheckoutSagaResponse(saga);

        // Then
        assertThat(response.status()).isEqualTo("CANCELLED");
        assertThat(response.currentStep()).isNull();
        assertThat(response.stepDeadline()).isNull();
        assertThat(response.cancellationReason()).isEqualTo("INSUFFICIENT_STOCK");
        assertThat(response.history())
                .filteredOn(step -> "FAILED".equals(step.status()))
                .extracting(SagaStepResponse::step, SagaStepResponse::failureCode)
                .containsExactly(tuple("STOCK_RESERVE", "INSUFFICIENT_STOCK"));
    }
}
