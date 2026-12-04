package com.deveyk.orderflow.orchestrator.application.checkout.handler;

import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaReadPort;
import com.deveyk.orderflow.orchestrator.application.checkout.usecase.GetCheckoutSagaUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.exception.CheckoutSagaNotFoundException;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.orchestrator.testsupport.CheckoutSagaScenarios;
import com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData;
import com.deveyk.orderflow.shared.testsupport.OrderflowUnitTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.Mockito;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GetCheckoutSagaUseCaseHandlerTest extends OrderflowUnitTest {

    private static final OrderId ORDER_ID = OrchestratorValidTestData.Order.ORDER_ID;

    @Mock
    private CheckoutSagaReadPort checkoutSagaReadPort;

    @Test
    @DisplayName("Saga siparişin id'siyle okunur")
    void givenStoredSaga_whenHandle_thenReturned() {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.started();
        Mockito.when(checkoutSagaReadPort.findById(ORDER_ID)).thenReturn(Optional.of(saga));

        // When
        final CheckoutSaga result = new GetCheckoutSagaUseCaseHandler(checkoutSagaReadPort).handle(new GetCheckoutSagaUseCase(ORDER_ID));

        // Then
        assertThat(result).isSameAs(saga);
    }

    @Test
    @DisplayName("Saga yoksa CheckoutSagaNotFoundException (404)")
    void givenNoSaga_whenHandle_thenNotFound() {
        // Given
        Mockito.when(checkoutSagaReadPort.findById(ORDER_ID)).thenReturn(Optional.empty());

        // When / Then
        assertThatThrownBy(() -> new GetCheckoutSagaUseCaseHandler(checkoutSagaReadPort).handle(new GetCheckoutSagaUseCase(ORDER_ID)))
                .isInstanceOf(CheckoutSagaNotFoundException.class);
    }
}
