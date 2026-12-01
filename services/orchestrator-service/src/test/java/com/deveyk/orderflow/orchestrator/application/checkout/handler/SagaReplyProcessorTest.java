package com.deveyk.orderflow.orchestrator.application.checkout.handler;

import ch.qos.logback.classic.Level;
import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaCommandPort;
import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaReadPort;
import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaSavePort;
import com.deveyk.orderflow.orchestrator.domain.checkout.exception.CheckoutSagaNotFoundException;
import com.deveyk.orderflow.orchestrator.domain.checkout.exception.InvalidSagaStateException;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSagaStep;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaCommand;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaStatus;
import com.deveyk.orderflow.orchestrator.testsupport.CheckoutSagaScenarios;
import com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData;
import com.deveyk.orderflow.shared.testsupport.OrderflowUnitTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.Mockito;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData.POLICY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SagaReplyProcessorTest extends OrderflowUnitTest {

    private static final OrderId ORDER_ID = OrchestratorValidTestData.Order.ORDER_ID;
    private static final Instant LATER = OrchestratorValidTestData.NOW.plusSeconds(35);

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
    @DisplayName("Saga değiştiyse kaydedilir ve yeni adımın komutu gönderilir")
    void givenReplyMovesSaga_whenProcess_thenSavedAndNextCommandSent() {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.at(CheckoutSagaStep.STOCK_RESERVE);
        Mockito.when(checkoutSagaReadPort.findById(ORDER_ID)).thenReturn(Optional.of(saga));

        // When
        processor.process(ORDER_ID, "stock.reserved", s -> s.onStockReserved(UUID.randomUUID(), LATER, POLICY));

        // Then
        Mockito.verify(checkoutSagaSavePort).update(saga);
        Mockito.verify(checkoutSagaCommandPort).send(new SagaCommand.AuthorizePayment(ORDER_ID, OrchestratorValidTestData.Customer.CUSTOMER_ID,
                OrchestratorValidTestData.Order.TOTAL_AMOUNT_MONEY));
        assertThat(logTracker.findMessage(Level.INFO, "Checkout saga moved orderId=" + ORDER_ID.value() + " reply=stock.reserved status=RUNNING step=PAYMENT_AUTHORIZE"))
                .isPresent();
    }

    @Test
    @DisplayName("Saga bittiyse kaydedilir, komut gönderilmez")
    void givenLastReply_whenProcess_thenSavedWithoutCommand() {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.at(CheckoutSagaStep.ORDER_COMPLETE);
        Mockito.when(checkoutSagaReadPort.findById(ORDER_ID)).thenReturn(Optional.of(saga));

        // When
        processor.process(ORDER_ID, "order.completed", s -> s.onOrderCompleted(UUID.randomUUID(), LATER, POLICY));

        // Then
        assertThat(saga.getStatus()).isEqualTo(SagaStatus.COMPLETED);
        Mockito.verify(checkoutSagaSavePort).update(saga);
        Mockito.verifyNoInteractions(checkoutSagaCommandPort);
    }

    @Test
    @DisplayName("Yok sayılan cevap: kaydedilmez, komut gönderilmez, INFO yazılır")
    void givenIgnoredReply_whenProcess_thenNothingSavedOrSent() {
        // Given
        Mockito.when(checkoutSagaReadPort.findById(ORDER_ID)).thenReturn(Optional.of(CheckoutSagaScenarios.at(CheckoutSagaStep.PAYMENT_CAPTURE)));

        // When
        processor.process(ORDER_ID, "payment.authorized", s -> s.onPaymentAuthorized(UUID.randomUUID(), LATER, POLICY));

        // Then
        Mockito.verifyNoInteractions(checkoutSagaSavePort, checkoutSagaCommandPort);
        assertThat(logTracker.findMessage(Level.INFO, "Checkout saga reply ignored orderId=" + ORDER_ID.value() + " reply=payment.authorized"))
                .isPresent();
    }

    @Test
    @DisplayName("Beklenemeyecek cevap InvalidSagaStateException olarak yukarı çıkar; kaydedilmez, komut gönderilmez")
    void givenUnexpectedReply_whenProcess_thenInvalidSagaState() {
        // Given
        Mockito.when(checkoutSagaReadPort.findById(ORDER_ID)).thenReturn(Optional.of(CheckoutSagaScenarios.at(CheckoutSagaStep.STOCK_RESERVE)));

        // When / Then
        assertThatThrownBy(() -> processor.process(ORDER_ID, "payment.captured", s -> s.onPaymentCaptured(UUID.randomUUID(), LATER, POLICY)))
                .isInstanceOf(InvalidSagaStateException.class);
        Mockito.verifyNoInteractions(checkoutSagaSavePort, checkoutSagaCommandPort);
    }

    @Test
    @DisplayName("Saga yoksa CheckoutSagaNotFoundException (kısa retry); cevap uygulanmaz")
    void givenNoSaga_whenProcess_thenNotFound() {
        // Given
        Mockito.when(checkoutSagaReadPort.findById(ORDER_ID)).thenReturn(Optional.empty());

        // When / Then
        assertThatThrownBy(() -> processor.process(ORDER_ID, "stock.reserved", s -> s.onStockReserved(UUID.randomUUID(), LATER, POLICY)))
                .isInstanceOf(CheckoutSagaNotFoundException.class);
        Mockito.verifyNoInteractions(checkoutSagaSavePort, checkoutSagaCommandPort);
    }
}
