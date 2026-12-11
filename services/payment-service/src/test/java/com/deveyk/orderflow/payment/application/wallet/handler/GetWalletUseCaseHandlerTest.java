package com.deveyk.orderflow.payment.application.wallet.handler;

import com.deveyk.orderflow.payment.application.wallet.port.WalletReadPort;
import com.deveyk.orderflow.payment.application.wallet.usecase.GetWalletUseCase;
import com.deveyk.orderflow.payment.domain.common.model.CustomerId;
import com.deveyk.orderflow.payment.domain.wallet.exception.WalletNotFoundException;
import com.deveyk.orderflow.payment.domain.wallet.model.Wallet;
import com.deveyk.orderflow.payment.testsupport.PaymentValidTestData;
import com.deveyk.orderflow.payment.testsupport.builder.WalletBuilder;
import com.deveyk.orderflow.shared.testsupport.OrderflowUnitTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.Mockito;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GetWalletUseCaseHandlerTest extends OrderflowUnitTest {

    private static final CustomerId CUSTOMER_ID = PaymentValidTestData.Customer.CUSTOMER_ID;

    @Mock
    private WalletReadPort walletReadPort;

    private GetWalletUseCaseHandler handler;

    @BeforeEach
    void setUpHandler() {
        handler = new GetWalletUseCaseHandler(walletReadPort);
    }

    @Test
    @DisplayName("Müşterinin cüzdanı döner")
    void givenWallet_whenHandle_thenReturned() {
        // Given
        final Wallet wallet = new WalletBuilder()
                .withValidValues()
                .build();

        Mockito.when(walletReadPort.findById(CUSTOMER_ID)).thenReturn(Optional.of(wallet));

        // When / Then
        assertThat(handler.handle(new GetWalletUseCase(CUSTOMER_ID))).isSameAs(wallet);
    }

    @Test
    @DisplayName("Cüzdan yoksa WalletNotFoundException (404)")
    void givenNoWallet_whenHandle_thenNotFound() {
        // Given
        Mockito.when(walletReadPort.findById(CUSTOMER_ID)).thenReturn(Optional.empty());

        // When / Then
        assertThatThrownBy(() -> handler.handle(new GetWalletUseCase(CUSTOMER_ID))).isInstanceOf(WalletNotFoundException.class);
    }
}
