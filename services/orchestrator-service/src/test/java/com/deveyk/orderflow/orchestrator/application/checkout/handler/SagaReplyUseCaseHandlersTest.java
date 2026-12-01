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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.Mockito;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Stream;

import static com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData.POLICY;
import static org.assertj.core.api.Assertions.assertThat;

// Dokuz cevap handler'ı doğru saga metodunu çağırıyor mu? Gerçek SagaReplyProcessor ile, port'lar mock.
class SagaReplyUseCaseHandlersTest extends OrderflowUnitTest {

    private static final OrderId ORDER_ID = OrchestratorValidTestData.Order.ORDER_ID;
    private static final Clock CLOCK = Clock.fixed(OrchestratorValidTestData.NOW.plusSeconds(35), ZoneOffset.UTC);

    @Mock
    private CheckoutSagaReadPort checkoutSagaReadPort;

    @Mock
    private CheckoutSagaSavePort checkoutSagaSavePort;

    @Mock
    private CheckoutSagaCommandPort checkoutSagaCommandPort;

    static Stream<Arguments> replies() {
        return Stream.of(
                Arguments.of(CheckoutSagaStep.STOCK_RESERVE, "stock.reserved",
                        handle(p -> new ApplyStockReservedUseCaseHandler(p, POLICY, CLOCK)
                                .handle(new ApplyStockReservedUseCase(ORDER_ID, UUID.randomUUID()))),
                        SagaStatus.RUNNING, new SagaCommand.AuthorizePayment(ORDER_ID, OrchestratorValidTestData.Customer.CUSTOMER_ID,
                                OrchestratorValidTestData.Order.TOTAL_AMOUNT_MONEY)),
                Arguments.of(CheckoutSagaStep.STOCK_RESERVE, "stock.reserve.failed",
                        handle(p -> new ApplyStockReserveFailedUseCaseHandler(p, POLICY, CLOCK)
                                .handle(new ApplyStockReserveFailedUseCase(ORDER_ID, UUID.randomUUID(), StockRejectionReason.INSUFFICIENT_STOCK))),
                        SagaStatus.COMPENSATING, new SagaCommand.CancelOrder(ORDER_ID, CancellationReason.INSUFFICIENT_STOCK)),
                Arguments.of(CheckoutSagaStep.PAYMENT_AUTHORIZE, "payment.authorized",
                        handle(p -> new ApplyPaymentAuthorizedUseCaseHandler(p, POLICY, CLOCK)
                                .handle(new ApplyPaymentAuthorizedUseCase(ORDER_ID, UUID.randomUUID()))),
                        SagaStatus.RUNNING, new SagaCommand.CapturePayment(ORDER_ID)),
                Arguments.of(CheckoutSagaStep.PAYMENT_AUTHORIZE, "payment.authorize.failed",
                        handle(p -> new ApplyPaymentAuthorizeFailedUseCaseHandler(p, POLICY, CLOCK)
                                .handle(new ApplyPaymentAuthorizeFailedUseCase(ORDER_ID, UUID.randomUUID(), PaymentDeclineReason.WALLET_NOT_FOUND))),
                        SagaStatus.COMPENSATING, new SagaCommand.ReleaseStock(ORDER_ID)),
                Arguments.of(CheckoutSagaStep.PAYMENT_CAPTURE, "payment.captured",
                        handle(p -> new ApplyPaymentCapturedUseCaseHandler(p, POLICY, CLOCK)
                                .handle(new ApplyPaymentCapturedUseCase(ORDER_ID, UUID.randomUUID()))),
                        SagaStatus.RUNNING, new SagaCommand.CompleteOrder(ORDER_ID)),
                Arguments.of(CheckoutSagaStep.ORDER_COMPLETE, "order.completed",
                        handle(p -> new ApplyOrderCompletedUseCaseHandler(p, POLICY, CLOCK)
                                .handle(new ApplyOrderCompletedUseCase(ORDER_ID, UUID.randomUUID()))),
                        SagaStatus.COMPLETED, null),
                Arguments.of(CheckoutSagaStep.PAYMENT_VOID, "payment.voided",
                        handle(p -> new ApplyPaymentVoidedUseCaseHandler(p, POLICY, CLOCK)
                                .handle(new ApplyPaymentVoidedUseCase(ORDER_ID, UUID.randomUUID()))),
                        SagaStatus.COMPENSATING, new SagaCommand.ReleaseStock(ORDER_ID)),
                Arguments.of(CheckoutSagaStep.STOCK_RELEASE, "stock.released",
                        handle(p -> new ApplyStockReleasedUseCaseHandler(p, POLICY, CLOCK)
                                .handle(new ApplyStockReleasedUseCase(ORDER_ID, UUID.randomUUID()))),
                        SagaStatus.COMPENSATING, new SagaCommand.CancelOrder(ORDER_ID, CancellationReason.PAYMENT_DECLINED)),
                Arguments.of(CheckoutSagaStep.ORDER_CANCEL, "order.cancelled",
                        handle(p -> new ApplyOrderCancelledUseCaseHandler(p, POLICY, CLOCK)
                                .handle(new ApplyOrderCancelledUseCase(ORDER_ID, UUID.randomUUID()))),
                        SagaStatus.CANCELLED, null));
    }

    @ParameterizedTest(name = "{0} + {1} → {3}")
    @MethodSource("replies")
    @DisplayName("Her cevap handler'ı kendi saga metodunu çağırır: saga kaydedilir, varsa yeni adımın komutu gönderilir")
    void givenWaitingStep_whenReplyHandled_thenSagaMovedAndNextCommandSent(final CheckoutSagaStep step, final String reply,
                                                                          final Function<SagaReplyProcessor, CheckoutSaga> handleReply,
                                                                          final SagaStatus expectedStatus, final SagaCommand expectedCommand) {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.at(step);
        Mockito.when(checkoutSagaReadPort.findById(ORDER_ID)).thenReturn(Optional.of(saga));

        // When
        handleReply.apply(new SagaReplyProcessor(checkoutSagaReadPort, checkoutSagaSavePort, checkoutSagaCommandPort));

        // Then
        assertThat(saga.getStatus()).as(reply).isEqualTo(expectedStatus);
        Mockito.verify(checkoutSagaSavePort).update(saga);
        if (expectedCommand == null) {
            Mockito.verifyNoInteractions(checkoutSagaCommandPort);
        } else {
            Mockito.verify(checkoutSagaCommandPort).send(expectedCommand);
        }
    }

    // Arguments.of'ta lambda'ya tip vermek için
    private static Function<SagaReplyProcessor, CheckoutSaga> handle(final Function<SagaReplyProcessor, CheckoutSaga> handleReply) {
        return handleReply;
    }
}
