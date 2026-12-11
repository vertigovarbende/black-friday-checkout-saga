package com.deveyk.orderflow.payment.adapter.in.web.controller;

import com.deveyk.orderflow.payment.adapter.in.web.facade.WalletFacade;
import com.deveyk.orderflow.payment.adapter.in.web.mapper.WalletToResponseMapper;
import com.deveyk.orderflow.payment.domain.wallet.exception.WalletErrorCode;
import com.deveyk.orderflow.payment.domain.wallet.exception.WalletNotFoundException;
import com.deveyk.orderflow.payment.domain.wallet.model.Wallet;
import com.deveyk.orderflow.payment.testsupport.PaymentValidTestData;
import com.deveyk.orderflow.payment.testsupport.builder.WalletBuilder;
import com.deveyk.orderflow.shared.testsupport.OrderflowRestControllerTest;
import com.deveyk.orderflow.shared.testsupport.web.OrderflowMockMvcRequestBuilders;
import com.deveyk.orderflow.shared.testsupport.web.OrderflowMockResultMatchersBuilders;
import com.deveyk.orderflow.shared.web.error.CommonErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.UUID;

@WebMvcTest(WalletController.class)
class WalletControllerTest extends OrderflowRestControllerTest {

    private static final String BASE_PATH = "/api/v1/wallets";
    private static final UUID CUSTOMER_ID = PaymentValidTestData.Customer.ID;

    @MockitoBean
    private WalletFacade walletFacade;

    @Test
    @DisplayName("Cüzdan 200 döner: bakiye, bloke ve kullanılabilir tutar")
    void givenWallet_whenGetWallet_thenOkWithBalances() throws Exception {
        // Given
        final Wallet wallet = new WalletBuilder()
                .withValidValues()
                .withHeld("514.80")
                .build();

        Mockito.when(walletFacade.getWallet(CUSTOMER_ID)).thenReturn(WalletToResponseMapper.toWalletResponse(wallet));

        // When / Then
        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.get(BASE_PATH + "/" + CUSTOMER_ID))
                .andExpect(OrderflowMockResultMatchersBuilders.status().isOk())
                .andExpect(OrderflowMockResultMatchersBuilders.response("customerId").value(CUSTOMER_ID.toString()))
                .andExpect(OrderflowMockResultMatchersBuilders.response("balance.amount").value("1000.00"))
                .andExpect(OrderflowMockResultMatchersBuilders.response("held.amount").value("514.80"))
                .andExpect(OrderflowMockResultMatchersBuilders.response("available.amount").value("485.20"))
                .andExpect(OrderflowMockResultMatchersBuilders.response("available.currency").value("TRY"));
    }

    @Test
    @DisplayName("Cüzdanı olmayan müşteri 404 PAY_201")
    void givenUnknownCustomer_whenGetWallet_thenNotFound() throws Exception {
        // Given
        Mockito.when(walletFacade.getWallet(CUSTOMER_ID)).thenThrow(new WalletNotFoundException(PaymentValidTestData.Customer.CUSTOMER_ID));

        // When / Then
        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.get(BASE_PATH + "/" + CUSTOMER_ID), WalletErrorCode.WALLET_NOT_FOUND)
                .andExpect(OrderflowMockResultMatchersBuilders.status().isNotFound());
    }

    @Test
    @DisplayName("UUID olmayan müşteri kimliği 400 GEN_004")
    void givenInvalidCustomerId_whenGetWallet_thenTypeMismatch() throws Exception {
        // When / Then
        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.get(BASE_PATH + "/not-a-uuid"), CommonErrorCode.TYPE_MISMATCH)
                .andExpect(OrderflowMockResultMatchersBuilders.status().isBadRequest());

        // Verify
        Mockito.verifyNoInteractions(walletFacade);
    }
}
