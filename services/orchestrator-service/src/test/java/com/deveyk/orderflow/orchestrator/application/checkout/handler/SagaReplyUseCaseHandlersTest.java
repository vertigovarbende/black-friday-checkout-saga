package com.deveyk.orderflow.orchestrator.application.checkout.handler;

import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaCommandPort;
import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaReadPort;
import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaSavePort;
import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyOrderCancelledUseCase;
import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyOrderCompletedUseCase;
import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyPaymentAuthorizeFailedUseCase;
import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyPaymentAuthorizedUseCase;
import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyPaymentCapturedUseCase;
import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyPaymentVoidedUseCase;
import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyStockReleasedUseCase;
import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyStockReserveFailedUseCase;
import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyStockReservedUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CancellationReason;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSagaStep;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.PaymentDeclineReason;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaCommand;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaStatus;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.StockRejectionReason;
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

import static com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData.POLICY;
import static org.assertj.core.api.Assertions.assertThat;

// Dokuz cevap handler'ı doğru saga metodunu çağırıyor mu? Gerçek SagaReplyProcessor ile, port'lar mock.
class SagaReplyUseCaseHandlersTest extends OrderflowUnitTest {

    private static final OrderId ORDER_ID = OrchestratorValidTestData.Order.ORDER_ID;
    private static final UUID MESSAGE_ID = UUID.fromString("0198a1b2-0000-7000-8000-00000000e401");
    private static final Clock CLOCK = Clock.fixed(OrchestratorValidTestData.NOW.plusSeconds(35), ZoneOffset.UTC);

    @Mock
    private CheckoutSagaReadPort checkoutSagaReadPort;

    @Mock
    private CheckoutSagaSavePort checkoutSagaSavePort;

    @Mock
    private CheckoutSagaCommandPort checkoutSagaCommandPort;

    private SagaReplyProcessor processor;

    @BeforeEach
    void setUpProcessor() {
        processor = new SagaReplyProcessor(checkoutSagaReadPort, checkoutSagaSavePort, checkoutSagaCommandPort);
    }

    @Test
    @DisplayName("stock.reserved: saga T3'e geçer, ödeme komutu gönderilir")
    void givenStockReserve_whenStockReserved_thenAuthorizePaymentSent() {
        // Given
        final CheckoutSaga saga = sagaAt(CheckoutSagaStep.STOCK_RESERVE);

        // When
        new ApplyStockReservedUseCaseHandler(processor, POLICY, CLOCK).handle(new ApplyStockReservedUseCase(ORDER_ID, MESSAGE_ID));

        // Then
        assertThat(saga.getStatus()).isEqualTo(SagaStatus.RUNNING);

        // Verify
        Mockito.verify(checkoutSagaSavePort).update(saga);
        Mockito.verify(checkoutSagaCommandPort).send(new SagaCommand.AuthorizePayment(ORDER_ID, OrchestratorValidTestData.Customer.CUSTOMER_ID,
                OrchestratorValidTestData.Order.TOTAL_AMOUNT_MONEY));
    }

    @Test
    @DisplayName("stock.reserve.failed: telafi başlar, siparişin iptal komutu ret sebebiyle gönderilir")
    void givenStockReserve_whenStockReserveFailed_thenCancelOrderSent() {
        // Given
        final CheckoutSaga saga = sagaAt(CheckoutSagaStep.STOCK_RESERVE);

        // When
        new ApplyStockReserveFailedUseCaseHandler(processor, POLICY, CLOCK)
                .handle(new ApplyStockReserveFailedUseCase(ORDER_ID, MESSAGE_ID, StockRejectionReason.INSUFFICIENT_STOCK));

        // Then
        assertThat(saga.getStatus()).isEqualTo(SagaStatus.COMPENSATING);

        // Verify
        Mockito.verify(checkoutSagaSavePort).update(saga);
        Mockito.verify(checkoutSagaCommandPort).send(new SagaCommand.CancelOrder(ORDER_ID, CancellationReason.INSUFFICIENT_STOCK));
    }

    @Test
    @DisplayName("payment.authorized: saga T4'e geçer, capture komutu gönderilir")
    void givenPaymentAuthorize_whenPaymentAuthorized_thenCapturePaymentSent() {
        // Given
        final CheckoutSaga saga = sagaAt(CheckoutSagaStep.PAYMENT_AUTHORIZE);

        // When
        new ApplyPaymentAuthorizedUseCaseHandler(processor, POLICY, CLOCK).handle(new ApplyPaymentAuthorizedUseCase(ORDER_ID, MESSAGE_ID));

        // Then
        assertThat(saga.getStatus()).isEqualTo(SagaStatus.RUNNING);

        // Verify
        Mockito.verify(checkoutSagaSavePort).update(saga);
        Mockito.verify(checkoutSagaCommandPort).send(new SagaCommand.CapturePayment(ORDER_ID));
    }

    @Test
    @DisplayName("payment.authorize.failed: telafi başlar, stok bırakma komutu gönderilir")
    void givenPaymentAuthorize_whenPaymentAuthorizeFailed_thenReleaseStockSent() {
        // Given
        final CheckoutSaga saga = sagaAt(CheckoutSagaStep.PAYMENT_AUTHORIZE);

        // When
        new ApplyPaymentAuthorizeFailedUseCaseHandler(processor, POLICY, CLOCK)
                .handle(new ApplyPaymentAuthorizeFailedUseCase(ORDER_ID, MESSAGE_ID, PaymentDeclineReason.WALLET_NOT_FOUND));

        // Then
        assertThat(saga.getStatus()).isEqualTo(SagaStatus.COMPENSATING);

        // Verify
        Mockito.verify(checkoutSagaSavePort).update(saga);
        Mockito.verify(checkoutSagaCommandPort).send(new SagaCommand.ReleaseStock(ORDER_ID));
    }

    @Test
    @DisplayName("payment.captured: saga T5'e geçer, siparişi tamamlama komutu gönderilir")
    void givenPaymentCapture_whenPaymentCaptured_thenCompleteOrderSent() {
        // Given
        final CheckoutSaga saga = sagaAt(CheckoutSagaStep.PAYMENT_CAPTURE);

        // When
        new ApplyPaymentCapturedUseCaseHandler(processor, POLICY, CLOCK).handle(new ApplyPaymentCapturedUseCase(ORDER_ID, MESSAGE_ID));

        // Then
        assertThat(saga.getStatus()).isEqualTo(SagaStatus.RUNNING);

        // Verify
        Mockito.verify(checkoutSagaSavePort).update(saga);
        Mockito.verify(checkoutSagaCommandPort).send(new SagaCommand.CompleteOrder(ORDER_ID));
    }

    @Test
    @DisplayName("order.completed: saga biter, komut gönderilmez")
    void givenOrderComplete_whenOrderCompleted_thenCompletedWithoutCommand() {
        // Given
        final CheckoutSaga saga = sagaAt(CheckoutSagaStep.ORDER_COMPLETE);

        // When
        new ApplyOrderCompletedUseCaseHandler(processor, POLICY, CLOCK).handle(new ApplyOrderCompletedUseCase(ORDER_ID, MESSAGE_ID));

        // Then
        assertThat(saga.getStatus()).isEqualTo(SagaStatus.COMPLETED);

        // Verify
        Mockito.verify(checkoutSagaSavePort).update(saga);
        Mockito.verifyNoInteractions(checkoutSagaCommandPort);
    }

    @Test
    @DisplayName("payment.voided: telafi C2'ye geçer, stok bırakma komutu gönderilir")
    void givenPaymentVoid_whenPaymentVoided_thenReleaseStockSent() {
        // Given
        final CheckoutSaga saga = sagaAt(CheckoutSagaStep.PAYMENT_VOID);

        // When
        new ApplyPaymentVoidedUseCaseHandler(processor, POLICY, CLOCK).handle(new ApplyPaymentVoidedUseCase(ORDER_ID, MESSAGE_ID));

        // Then
        assertThat(saga.getStatus()).isEqualTo(SagaStatus.COMPENSATING);

        // Verify
        Mockito.verify(checkoutSagaSavePort).update(saga);
        Mockito.verify(checkoutSagaCommandPort).send(new SagaCommand.ReleaseStock(ORDER_ID));
    }

    @Test
    @DisplayName("stock.released: telafi C1'e geçer, siparişin iptal komutu kayıtlı sebeple gönderilir")
    void givenStockRelease_whenStockReleased_thenCancelOrderSent() {
        // Given
        final CheckoutSaga saga = sagaAt(CheckoutSagaStep.STOCK_RELEASE);

        // When
        new ApplyStockReleasedUseCaseHandler(processor, POLICY, CLOCK).handle(new ApplyStockReleasedUseCase(ORDER_ID, MESSAGE_ID));

        // Then
        assertThat(saga.getStatus()).isEqualTo(SagaStatus.COMPENSATING);

        // Verify
        Mockito.verify(checkoutSagaSavePort).update(saga);
        Mockito.verify(checkoutSagaCommandPort).send(new SagaCommand.CancelOrder(ORDER_ID, CancellationReason.PAYMENT_DECLINED));
    }

    @Test
    @DisplayName("order.cancelled: saga CANCELLED olur, komut gönderilmez")
    void givenOrderCancel_whenOrderCancelled_thenCancelledWithoutCommand() {
        // Given
        final CheckoutSaga saga = sagaAt(CheckoutSagaStep.ORDER_CANCEL);

        // When
        new ApplyOrderCancelledUseCaseHandler(processor, POLICY, CLOCK).handle(new ApplyOrderCancelledUseCase(ORDER_ID, MESSAGE_ID));

        // Then
        assertThat(saga.getStatus()).isEqualTo(SagaStatus.CANCELLED);

        // Verify
        Mockito.verify(checkoutSagaSavePort).update(saga);
        Mockito.verifyNoInteractions(checkoutSagaCommandPort);
    }

    // Senaryodaki saga'yı kurar ve okuma port'unu ona bağlar.
    private CheckoutSaga sagaAt(final CheckoutSagaStep step) {
        final CheckoutSaga saga = CheckoutSagaScenarios.at(step);
        Mockito.when(checkoutSagaReadPort.findById(ORDER_ID)).thenReturn(Optional.of(saga));
        return saga;
    }
}
