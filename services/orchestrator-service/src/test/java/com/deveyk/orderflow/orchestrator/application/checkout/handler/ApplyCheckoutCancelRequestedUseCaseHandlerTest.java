package com.deveyk.orderflow.orchestrator.application.checkout.handler;

import ch.qos.logback.classic.Level;
import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaEventPort;
import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaReadPort;
import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaSavePort;
import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyCheckoutCancelRequestedUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.exception.CheckoutSagaNotFoundException;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CancelRejectionReason;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSagaStep;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.orchestrator.testsupport.CheckoutSagaScenarios;
import com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData;
import com.deveyk.orderflow.shared.testsupport.OrderflowUnitTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.Mockito;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ApplyCheckoutCancelRequestedUseCaseHandlerTest extends OrderflowUnitTest {

    private static final OrderId ORDER_ID = OrchestratorValidTestData.Order.ORDER_ID;
    private static final Clock CLOCK = Clock.fixed(OrchestratorValidTestData.NOW.plusSeconds(35), ZoneOffset.UTC);

    @Mock
    private CheckoutSagaReadPort checkoutSagaReadPort;

    @Mock
    private CheckoutSagaSavePort checkoutSagaSavePort;

    @Mock
    private CheckoutSagaEventPort checkoutSagaEventPort;

    private ApplyCheckoutCancelRequestedUseCaseHandler handler;

    @BeforeEach
    void setUpHandler() {
        handler = new ApplyCheckoutCancelRequestedUseCaseHandler(checkoutSagaReadPort, checkoutSagaSavePort, checkoutSagaEventPort, CLOCK);
    }

    @Test
    @DisplayName("T2'de kabul: saga işaretle kaydedilir; ret yayınlanmaz, komut gönderilmez")
    void givenSagaAtStockReserve_whenHandle_thenAcceptedAndSaved() {
        // Given
        final CheckoutSaga saga = stored(CheckoutSagaScenarios.at(CheckoutSagaStep.STOCK_RESERVE));

        // When
        final CheckoutSaga result = handler.handle(new ApplyCheckoutCancelRequestedUseCase(ORDER_ID, UUID.randomUUID()));

        // Then
        assertThat(result.isCancelRequested()).isTrue();
        assertThat(logTracker.findMessage(Level.INFO, "Checkout cancel request accepted orderId=" + ORDER_ID.value() + " step=STOCK_RESERVE")).isPresent();

        // Verify
        Mockito.verify(checkoutSagaSavePort, Mockito.times(1)).update(saga);
        Mockito.verifyNoInteractions(checkoutSagaEventPort);
    }

    @Test
    @DisplayName("T4'te ret: saga (geçmişe yazılan ret) kaydedilir ve checkout.cancel.rejected ALREADY_CAPTURED ile yayınlanır")
    void givenSagaAtPaymentCapture_whenHandle_thenRejectedAndPublished() {
        // Given
        final CheckoutSaga saga = stored(CheckoutSagaScenarios.at(CheckoutSagaStep.PAYMENT_CAPTURE));

        // When
        handler.handle(new ApplyCheckoutCancelRequestedUseCase(ORDER_ID, UUID.randomUUID()));

        // Then
        assertThat(logTracker.findMessage(Level.INFO, "Checkout cancel request rejected orderId=" + ORDER_ID.value() + " reason=ALREADY_CAPTURED")).isPresent();

        // Verify
        Mockito.verify(checkoutSagaSavePort, Mockito.times(1)).update(saga);
        Mockito.verify(checkoutSagaEventPort, Mockito.times(1)).publishCancelRejected(saga, CancelRejectionReason.ALREADY_CAPTURED);
    }

    @Test
    @DisplayName("Tamamlanmış saga'da ret: checkout.cancel.rejected ALREADY_COMPLETED ile yayınlanır")
    void givenCompletedSaga_whenHandle_thenRejectedAlreadyCompleted() {
        // Given
        final CheckoutSaga saga = stored(CheckoutSagaScenarios.completed());

        // When
        handler.handle(new ApplyCheckoutCancelRequestedUseCase(ORDER_ID, UUID.randomUUID()));

        // Verify
        Mockito.verify(checkoutSagaSavePort, Mockito.times(1)).update(saga);
        Mockito.verify(checkoutSagaEventPort, Mockito.times(1)).publishCancelRejected(saga, CancelRejectionReason.ALREADY_COMPLETED);
    }

    @Test
    @DisplayName("Telafideki saga'da istek yok sayılır: kayıt ve yayın yok, INFO")
    void givenCompensatingSaga_whenHandle_thenIgnored() {
        // Given
        stored(CheckoutSagaScenarios.at(CheckoutSagaStep.STOCK_RELEASE));

        // When
        handler.handle(new ApplyCheckoutCancelRequestedUseCase(ORDER_ID, UUID.randomUUID()));

        // Then
        assertThat(logTracker.findMessage(Level.INFO, "Checkout cancel request ignored orderId=" + ORDER_ID.value() + " status=COMPENSATING step=STOCK_RELEASE")).isPresent();

        // Verify
        Mockito.verifyNoInteractions(checkoutSagaSavePort, checkoutSagaEventPort);
    }

    @Test
    @DisplayName("Saga yoksa CheckoutSagaNotFoundException: kısa retry'a girer (istek order.created'dan önce gelebilir)")
    void givenNoSaga_whenHandle_thenNotFound() {
        // Given
        Mockito.when(checkoutSagaReadPort.findById(ORDER_ID)).thenReturn(Optional.empty());

        // When / Then
        assertThatThrownBy(() -> handler.handle(new ApplyCheckoutCancelRequestedUseCase(ORDER_ID, UUID.randomUUID())))
                .isInstanceOf(CheckoutSagaNotFoundException.class);

        // Verify
        Mockito.verifyNoInteractions(checkoutSagaSavePort, checkoutSagaEventPort);
    }

    private CheckoutSaga stored(final CheckoutSaga saga) {
        Mockito.when(checkoutSagaReadPort.findById(ORDER_ID)).thenReturn(Optional.of(saga));
        return saga;
    }
}
