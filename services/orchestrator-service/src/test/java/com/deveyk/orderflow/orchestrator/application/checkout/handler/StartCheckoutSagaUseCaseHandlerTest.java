package com.deveyk.orderflow.orchestrator.application.checkout.handler;

import ch.qos.logback.classic.Level;
import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaCommandPort;
import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaReadPort;
import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaSavePort;
import com.deveyk.orderflow.orchestrator.application.checkout.usecase.StartCheckoutSagaUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.exception.CheckoutSagaErrorCode;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSagaStep;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaCommand;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaStatus;
import com.deveyk.orderflow.orchestrator.testsupport.CheckoutSagaScenarios;
import com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData;
import com.deveyk.orderflow.orchestrator.testsupport.builder.StartCheckoutSagaUseCaseBuilder;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;
import com.deveyk.orderflow.shared.testsupport.OrderflowUnitTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Mockito;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StartCheckoutSagaUseCaseHandlerTest extends OrderflowUnitTest {

    private static final OrderId ORDER_ID = OrchestratorValidTestData.Order.ORDER_ID;

    @Mock
    private CheckoutSagaReadPort checkoutSagaReadPort;

    @Mock
    private CheckoutSagaSavePort checkoutSagaSavePort;

    @Mock
    private CheckoutSagaCommandPort checkoutSagaCommandPort;

    private StartCheckoutSagaUseCaseHandler handler;

    @BeforeEach
    void setUpHandler() {
        handler = new StartCheckoutSagaUseCaseHandler(checkoutSagaReadPort, checkoutSagaSavePort, checkoutSagaCommandPort,
                OrchestratorValidTestData.POLICY, Clock.fixed(OrchestratorValidTestData.NOW, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("Yeni sipariş: saga RUNNING · T2 olarak kaydedilir, stock.reserve.requested siparişin satırlarıyla gönderilir")
    void givenNewOrder_whenHandle_thenSagaCreatedAndStockReserveRequested() {
        // Given
        final StartCheckoutSagaUseCase useCase = new StartCheckoutSagaUseCaseBuilder()
                .withValidValues()
                .build();

        Mockito.when(checkoutSagaReadPort.findById(ORDER_ID)).thenReturn(Optional.empty());

        // When
        handler.handle(useCase);

        // Then
        final ArgumentCaptor<CheckoutSaga> created = ArgumentCaptor.forClass(CheckoutSaga.class);
        Mockito.verify(checkoutSagaSavePort).create(created.capture());
        assertThat(created.getValue().getStatus()).isEqualTo(SagaStatus.RUNNING);
        assertThat(created.getValue().getCurrentStep()).contains(CheckoutSagaStep.STOCK_RESERVE);
        assertThat(created.getValue().getHistory().getFirst().messageId()).isEqualTo(useCase.messageId());
        Mockito.verify(checkoutSagaCommandPort).send(new SagaCommand.ReserveStock(ORDER_ID, List.of(OrchestratorValidTestData.Order.LINE)));
        Mockito.verifyNoMoreInteractions(checkoutSagaCommandPort);
    }

    @Test
    @DisplayName("Saga zaten varsa (yeni eventId'li order.created) bir şey kaydedilmez, komut gönderilmez")
    void givenSagaExists_whenHandle_thenNothingChanges() {
        // Given
        Mockito.when(checkoutSagaReadPort.findById(ORDER_ID)).thenReturn(Optional.of(CheckoutSagaScenarios.at(CheckoutSagaStep.PAYMENT_AUTHORIZE)));

        final StartCheckoutSagaUseCase useCase = new StartCheckoutSagaUseCaseBuilder()
                .withValidValues()
                .build();

        // When
        handler.handle(useCase);

        // Then
        Mockito.verifyNoInteractions(checkoutSagaSavePort, checkoutSagaCommandPort);
        assertThat(logTracker.findMessage(Level.INFO, "Checkout saga already started, order created ignored orderId=" + ORDER_ID.value())).isPresent();
    }

    @Test
    @DisplayName("Satırsız sipariş saga başlatamaz: CHECKOUT_LINES_REQUIRED")
    void givenNoLines_whenCreateUseCase_thenLinesRequired() {
        // When / Then
        assertThatThrownBy(() -> new StartCheckoutSagaUseCaseBuilder()
                        .withValidValues()
                        .withLines(List.of())
                        .build())
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(CheckoutSagaErrorCode.CHECKOUT_LINES_REQUIRED));
    }
}
