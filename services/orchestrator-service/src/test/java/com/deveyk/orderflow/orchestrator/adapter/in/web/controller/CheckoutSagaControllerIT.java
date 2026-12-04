package com.deveyk.orderflow.orchestrator.adapter.in.web.controller;

import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaSavePort;
import com.deveyk.orderflow.orchestrator.domain.checkout.exception.CheckoutSagaErrorCode;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSagaStep;
import com.deveyk.orderflow.orchestrator.testsupport.CheckoutSagaScenarios;
import com.deveyk.orderflow.orchestrator.testsupport.OrchestratorTestContainerConfiguration;
import com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData;
import com.deveyk.orderflow.shared.testsupport.web.OrderflowMockMvcRequestBuilders;
import com.deveyk.orderflow.shared.testsupport.web.OrderflowMockResultMatchersBuilders;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.result.MockMvcResultMatchers;

import java.util.UUID;

class CheckoutSagaControllerIT extends OrchestratorTestContainerConfiguration {

    private static final String BASE_PATH = "/api/v1/checkout-sagas";

    @Autowired
    private CheckoutSagaSavePort checkoutSagaSavePort;

    @Test
    @DisplayName("Kayıtlı saga DB'den okunur: durum, adım ve geçmiş sırasıyla")
    void givenStoredSaga_whenGet_thenStateAndHistoryFromDatabase() throws Exception {
        // Given
        checkoutSagaSavePort.create(CheckoutSagaScenarios.at(CheckoutSagaStep.PAYMENT_AUTHORIZE));

        // When / Then
        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.get(BASE_PATH + "/" + OrchestratorValidTestData.Order.ID))
                .andExpect(OrderflowMockResultMatchersBuilders.status().isOk())
                .andExpect(MockMvcResultMatchers.jsonPath("$.status").value("RUNNING"))
                .andExpect(MockMvcResultMatchers.jsonPath("$.currentStep").value("PAYMENT_AUTHORIZE"))
                .andExpect(MockMvcResultMatchers.jsonPath("$.totalAmount.amount").value("514.80"))
                .andExpect(MockMvcResultMatchers.jsonPath("$.history.length()").value(4))
                .andExpect(MockMvcResultMatchers.jsonPath("$.history[3].step").value("PAYMENT_AUTHORIZE"))
                .andExpect(MockMvcResultMatchers.jsonPath("$.history[3].status").value("STARTED"));
    }

    @Test
    @DisplayName("Saga'sı olmayan sipariş 404 ORC_001 döner")
    void givenNoSaga_whenGet_thenNotFound() throws Exception {
        // When / Then
        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.get(BASE_PATH + "/" + UUID.randomUUID()), CheckoutSagaErrorCode.SAGA_NOT_FOUND)
                .andExpect(OrderflowMockResultMatchersBuilders.status().isNotFound());
    }
}
