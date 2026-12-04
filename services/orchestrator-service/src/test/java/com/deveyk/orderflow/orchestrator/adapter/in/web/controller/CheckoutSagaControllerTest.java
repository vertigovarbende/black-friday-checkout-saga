package com.deveyk.orderflow.orchestrator.adapter.in.web.controller;

import com.deveyk.orderflow.orchestrator.adapter.in.web.facade.CheckoutSagaFacade;
import com.deveyk.orderflow.orchestrator.adapter.in.web.mapper.CheckoutSagaToResponseMapper;
import com.deveyk.orderflow.orchestrator.domain.checkout.exception.CheckoutSagaErrorCode;
import com.deveyk.orderflow.orchestrator.domain.checkout.exception.CheckoutSagaNotFoundException;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSagaStep;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.orchestrator.testsupport.CheckoutSagaScenarios;
import com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData;
import com.deveyk.orderflow.shared.testsupport.OrderflowRestControllerTest;
import com.deveyk.orderflow.shared.testsupport.web.OrderflowMockMvcRequestBuilders;
import com.deveyk.orderflow.shared.testsupport.web.OrderflowMockResultMatchersBuilders;
import com.deveyk.orderflow.shared.web.error.CommonErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.result.MockMvcResultMatchers;

import java.util.UUID;

@WebMvcTest(CheckoutSagaController.class)
class CheckoutSagaControllerTest extends OrderflowRestControllerTest {

    private static final String BASE_PATH = "/api/v1/checkout-sagas";
    private static final UUID ORDER_ID = OrchestratorValidTestData.Order.ID;

    @MockitoBean
    private CheckoutSagaFacade checkoutSagaFacade;

    @Test
    @DisplayName("Saga 200 döner: durum, adım, iptal işareti, tutar string; telafide olmayan saga'da sebep alanı yok")
    void givenRunningSaga_whenGet_thenOkWithStateAndHistory() throws Exception {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.at(CheckoutSagaStep.PAYMENT_AUTHORIZE);
        Mockito.when(checkoutSagaFacade.getCheckoutSaga(ORDER_ID)).thenReturn(CheckoutSagaToResponseMapper.toCheckoutSagaResponse(saga));

        // When / Then
        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.get(BASE_PATH + "/" + ORDER_ID))
                .andExpect(OrderflowMockResultMatchersBuilders.status().isOk())
                .andExpect(MockMvcResultMatchers.jsonPath("$.orderId").value(ORDER_ID.toString()))
                .andExpect(MockMvcResultMatchers.jsonPath("$.status").value("RUNNING"))
                .andExpect(MockMvcResultMatchers.jsonPath("$.currentStep").value("PAYMENT_AUTHORIZE"))
                .andExpect(MockMvcResultMatchers.jsonPath("$.cancelRequested").value(false))
                .andExpect(MockMvcResultMatchers.jsonPath("$.cancellationReason").doesNotExist())
                .andExpect(MockMvcResultMatchers.jsonPath("$.totalAmount.amount").value("514.80"))
                .andExpect(MockMvcResultMatchers.jsonPath("$.stepDeadline").value("2026-11-30T10:00:30Z"))
                .andExpect(MockMvcResultMatchers.jsonPath("$.history.length()").value(4))
                .andExpect(MockMvcResultMatchers.jsonPath("$.history[0].label").value("T1"))
                .andExpect(MockMvcResultMatchers.jsonPath("$.history[1].messageId").doesNotExist())
                .andExpect(MockMvcResultMatchers.jsonPath("$.version").doesNotExist());

        // Verify
        Mockito.verify(checkoutSagaFacade, Mockito.times(1)).getCheckoutSaga(ORDER_ID);
    }

    @Test
    @DisplayName("Saga'sı olmayan sipariş 404 ORC_001 döner")
    void givenUnknownSaga_whenGet_thenNotFound() throws Exception {
        // Given
        final OrderId orderId = new OrderId(UUID.randomUUID());
        Mockito.when(checkoutSagaFacade.getCheckoutSaga(orderId.value())).thenThrow(new CheckoutSagaNotFoundException(orderId));

        // When / Then
        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.get(BASE_PATH + "/" + orderId.value()), CheckoutSagaErrorCode.SAGA_NOT_FOUND)
                .andExpect(OrderflowMockResultMatchersBuilders.status().isNotFound());
    }

    @Test
    @DisplayName("UUID olmayan sipariş id'si 400 GEN_004 ile reddedilir")
    void givenInvalidOrderId_whenGet_thenTypeMismatch() throws Exception {
        // When / Then
        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.get(BASE_PATH + "/not-a-uuid"), CommonErrorCode.TYPE_MISMATCH)
                .andExpect(OrderflowMockResultMatchersBuilders.status().isBadRequest());

        // Verify
        Mockito.verifyNoInteractions(checkoutSagaFacade);
    }
}
