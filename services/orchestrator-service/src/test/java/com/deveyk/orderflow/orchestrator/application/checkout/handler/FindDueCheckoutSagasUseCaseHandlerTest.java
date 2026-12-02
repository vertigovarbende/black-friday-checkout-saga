package com.deveyk.orderflow.orchestrator.application.checkout.handler;

import com.deveyk.orderflow.orchestrator.application.checkout.model.DueCheckoutSaga;
import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaReadPort;
import com.deveyk.orderflow.orchestrator.application.checkout.usecase.FindDueCheckoutSagasUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.exception.CheckoutSagaErrorCode;
import com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;
import com.deveyk.orderflow.shared.testsupport.OrderflowUnitTest;
import com.deveyk.orderflow.shared.testsupport.time.MutableClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.Mockito;

import java.util.List;

import static com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FindDueCheckoutSagasUseCaseHandlerTest extends OrderflowUnitTest {

    @Mock
    private CheckoutSagaReadPort checkoutSagaReadPort;

    private final MutableClock clock = MutableClock.at(NOW);

    private FindDueCheckoutSagasUseCaseHandler handler;

    @BeforeEach
    void setUpHandler() {
        handler = new FindDueCheckoutSagasUseCaseHandler(checkoutSagaReadPort, clock);
    }

    @Test
    @DisplayName("Süresi şimdiye kadar dolmuş saga'lar limitle sorulur ve olduğu gibi döner")
    void givenDueSagas_whenHandle_thenAskedWithNowAndLimit() {
        // Given
        final List<DueCheckoutSaga> due = List.of(new DueCheckoutSaga(OrchestratorValidTestData.Order.ORDER_ID, "black-friday-checkout-1"));
        Mockito.when(checkoutSagaReadPort.findDue(NOW, 100)).thenReturn(due);

        // When
        final List<DueCheckoutSaga> found = handler.handle(new FindDueCheckoutSagasUseCase(100));

        // Then
        assertThat(found).isEqualTo(due);
    }

    @Test
    @DisplayName("Limit 1'den küçükse ORC_027")
    void givenZeroLimit_whenCreateUseCase_thenValidationError() {
        // When / Then
        assertThatThrownBy(() -> new FindDueCheckoutSagasUseCase(0))
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(CheckoutSagaErrorCode.DUE_SAGA_LIMIT_MUST_BE_POSITIVE));
        Mockito.verifyNoInteractions(checkoutSagaReadPort);
    }
}
