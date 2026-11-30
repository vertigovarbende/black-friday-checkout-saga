package com.deveyk.orderflow.payment.adapter.in.web.controller;

import com.deveyk.orderflow.payment.domain.wallet.exception.WalletErrorCode;
import com.deveyk.orderflow.payment.testsupport.PaymentTestContainerConfiguration;
import com.deveyk.orderflow.payment.testsupport.PaymentValidTestData;
import com.deveyk.orderflow.shared.testsupport.web.OrderflowMockMvcRequestBuilders;
import com.deveyk.orderflow.shared.testsupport.web.OrderflowMockResultMatchersBuilders;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

class WalletControllerIT extends PaymentTestContainerConfiguration {

    private static final String BASE_PATH = "/api/v1/wallets";

    @Test
    @DisplayName("Müşterinin cüzdanı DB'den okunur: 1000.00 TRY, bloke yok")
    void givenWallet_whenGetWallet_thenReadFromDatabase() throws Exception {
        // When / Then
        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.get(BASE_PATH + "/" + PaymentValidTestData.Customer.ID))
                .andExpect(OrderflowMockResultMatchersBuilders.status().isOk())
                .andExpect(OrderflowMockResultMatchersBuilders.response("balance.amount").value("1000.00"))
                .andExpect(OrderflowMockResultMatchersBuilders.response("held.amount").value("0.00"))
                .andExpect(OrderflowMockResultMatchersBuilders.response("available.amount").value("1000.00"));
    }

    @Test
    @DisplayName("Cüzdanı olmayan müşteri 404 PAY_201")
    void givenUnknownCustomer_whenGetWallet_thenNotFound() throws Exception {
        // When / Then
        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.get(BASE_PATH + "/" + UUID.randomUUID()), WalletErrorCode.WALLET_NOT_FOUND)
                .andExpect(OrderflowMockResultMatchersBuilders.status().isNotFound());
    }
}
