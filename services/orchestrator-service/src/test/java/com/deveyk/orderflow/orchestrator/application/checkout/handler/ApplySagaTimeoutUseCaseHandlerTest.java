package com.deveyk.orderflow.orchestrator.application.checkout.handler;

import ch.qos.logback.classic.Level;
import com.deveyk.orderflow.orchestrator.application.checkout.model.SagaTimeoutResult;
import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaCommandPort;
import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaReadPort;
import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaSavePort;
import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplySagaTimeoutUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.exception.CheckoutSagaNotFoundException;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSagaStep;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaCommand;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.TimeoutOutcome;
import com.deveyk.orderflow.orchestrator.testsupport.CheckoutSagaScenarios;
import com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData;
import com.deveyk.orderflow.shared.testsupport.time.MutableClock;
import com.deveyk.orderflow.shared.testsupport.OrderflowUnitTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.Mockito;

import java.util.Optional;

import static com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData.NOW;
import static com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData.STEP_TIMEOUT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ApplySagaTimeoutUseCaseHandlerTest extends OrderflowUnitTest {

    private static final OrderId ORDER_ID = OrchestratorValidTestData.Order.ORDER_ID;
    private static final ApplySagaTimeoutUseCase USE_CASE = new ApplySagaTimeoutUseCase(ORDER_ID);

    @Mock
    private CheckoutSagaReadPort checkoutSagaReadPort;

    @Mock
    private CheckoutSagaSavePort checkoutSagaSavePort;

    @Mock
    private CheckoutSagaCommandPort checkoutSagaCommandPort;

    private final MutableClock clock = MutableClock.at(NOW);

    private ApplySagaTimeoutUseCaseHandler handler;

    @BeforeEach
    void setUpHandler() {
        handler = new ApplySagaTimeoutUseCaseHandler(checkoutSagaReadPort, checkoutSagaSavePort, checkoutSagaCommandPort,
                OrchestratorValidTestData.POLICY, clock);
    }

    @Test
    @DisplayName("Süre dolmamışsa (zamanlayıcı seçtikten sonra cevap geldi) bir şey kaydedilmez, komut gönderilmez")
    void givenDeadlineNotReached_whenHandle_thenNothingChanges() {
        // Given
        Mockito.when(checkoutSagaReadPort.findById(ORDER_ID)).thenReturn(Optional.of(CheckoutSagaScenarios.at(CheckoutSagaStep.PAYMENT_AUTHORIZE)));
        clock.setTo(NOW.plusSeconds(10));

        // When
        final SagaTimeoutResult result = handler.handle(USE_CASE);

        // Then
        assertThat(result.outcome()).isEqualTo(TimeoutOutcome.NOT_DUE);
        Mockito.verifyNoInteractions(checkoutSagaSavePort, checkoutSagaCommandPort);
    }

    @Test
    @DisplayName("T3'te timeout: saga telafiye geçer, payment.void.requested gönderilir, WARN yazılır")
    void givenAuthorizeTimedOut_whenHandle_thenVoidRequested() {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.at(CheckoutSagaStep.PAYMENT_AUTHORIZE);
        Mockito.when(checkoutSagaReadPort.findById(ORDER_ID)).thenReturn(Optional.of(saga));
        clock.setTo(NOW.plus(STEP_TIMEOUT));

        // When
        final SagaTimeoutResult result = handler.handle(USE_CASE);

        // Then
        assertThat(result.outcome()).isEqualTo(TimeoutOutcome.COMPENSATION_STARTED);
        assertThat(saga.getCurrentStep()).contains(CheckoutSagaStep.PAYMENT_VOID);
        Mockito.verify(checkoutSagaSavePort).update(saga);
        Mockito.verify(checkoutSagaCommandPort).send(new SagaCommand.VoidPayment(ORDER_ID));
        Mockito.verifyNoMoreInteractions(checkoutSagaCommandPort);
        assertThat(logTracker.findMessage(Level.WARN, "Checkout saga step timed out orderId=" + ORDER_ID.value() + " step=PAYMENT_AUTHORIZE")).isPresent();
    }

    @Test
    @DisplayName("T4'te timeout: payment.capture.requested yeniden gönderilir")
    void givenCaptureTimedOut_whenHandle_thenCaptureRequestedAgain() {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.at(CheckoutSagaStep.PAYMENT_CAPTURE);
        Mockito.when(checkoutSagaReadPort.findById(ORDER_ID)).thenReturn(Optional.of(saga));
        clock.setTo(NOW.plus(STEP_TIMEOUT));

        // When
        final SagaTimeoutResult result = handler.handle(USE_CASE);

        // Then
        assertThat(result.outcome()).isEqualTo(TimeoutOutcome.RETRIED);
        assertThat(saga.getStepAttempts()).isEqualTo(2);
        Mockito.verify(checkoutSagaSavePort).update(saga);
        Mockito.verify(checkoutSagaCommandPort).send(new SagaCommand.CapturePayment(ORDER_ID));
        Mockito.verifyNoMoreInteractions(checkoutSagaCommandPort);
    }

    @Test
    @DisplayName("Deneme sınırında saga takılır: kaydedilir, komut gönderilmez, ERROR yazılır")
    void givenLastAttemptTimedOut_whenHandle_thenStuckWithoutCommand() {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.at(CheckoutSagaStep.PAYMENT_CAPTURE);
        for (int attempt = 1; attempt < OrchestratorValidTestData.MAX_STEP_ATTEMPTS; attempt++) {
            saga.onTimeout(saga.getStepDeadline().orElseThrow(), OrchestratorValidTestData.POLICY);
        }
        Mockito.when(checkoutSagaReadPort.findById(ORDER_ID)).thenReturn(Optional.of(saga));
        clock.setTo(saga.getStepDeadline().orElseThrow());

        // When
        final SagaTimeoutResult result = handler.handle(USE_CASE);

        // Then
        assertThat(result.outcome()).isEqualTo(TimeoutOutcome.STUCK);
        assertThat(saga.getStepDeadline()).isEmpty();
        Mockito.verify(checkoutSagaSavePort).update(saga);
        Mockito.verifyNoInteractions(checkoutSagaCommandPort);
        assertThat(logTracker.findMessage(Level.ERROR, "Checkout saga stuck, step will not be sent again orderId=" + ORDER_ID.value()
                + " step=PAYMENT_CAPTURE attempts=" + OrchestratorValidTestData.MAX_STEP_ATTEMPTS)).isPresent();
    }

    @Test
    @DisplayName("Saga yoksa CheckoutSagaNotFoundException")
    void givenNoSaga_whenHandle_thenNotFound() {
        // Given
        Mockito.when(checkoutSagaReadPort.findById(ORDER_ID)).thenReturn(Optional.empty());

        // When / Then
        assertThatThrownBy(() -> handler.handle(USE_CASE)).isInstanceOf(CheckoutSagaNotFoundException.class);
        Mockito.verifyNoInteractions(checkoutSagaSavePort, checkoutSagaCommandPort);
    }
}
