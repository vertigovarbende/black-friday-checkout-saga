package com.deveyk.orderflow.payment.application.payment.handler;

import com.deveyk.orderflow.payment.application.payment.port.PaymentReadPort;
import com.deveyk.orderflow.payment.application.payment.port.PaymentSagaEventPort;
import com.deveyk.orderflow.payment.application.payment.port.PaymentSavePort;
import com.deveyk.orderflow.payment.application.payment.usecase.AuthorizePaymentUseCase;
import com.deveyk.orderflow.payment.application.wallet.port.WalletReadPort;
import com.deveyk.orderflow.payment.application.wallet.port.WalletSavePort;
import com.deveyk.orderflow.payment.domain.common.model.CustomerId;
import com.deveyk.orderflow.payment.domain.payment.model.DeclineReason;
import com.deveyk.orderflow.payment.domain.payment.model.OrderId;
import com.deveyk.orderflow.payment.domain.payment.model.Payment;
import com.deveyk.orderflow.payment.domain.payment.model.PaymentStatus;
import com.deveyk.orderflow.payment.domain.wallet.model.Wallet;
import com.deveyk.orderflow.payment.testsupport.PaymentValidTestData;
import com.deveyk.orderflow.payment.testsupport.builder.AuthorizePaymentUseCaseBuilder;
import com.deveyk.orderflow.payment.testsupport.builder.PaymentBuilder;
import com.deveyk.orderflow.payment.testsupport.builder.WalletBuilder;
import com.deveyk.orderflow.shared.testsupport.OrderflowUnitTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.Mockito;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.Optional;

import static com.deveyk.orderflow.payment.testsupport.PaymentValidTestData.tryAmount;
import static org.assertj.core.api.Assertions.assertThat;

class AuthorizePaymentUseCaseHandlerTest extends OrderflowUnitTest {

    private static final OrderId ORDER_ID = PaymentValidTestData.Order.ORDER_ID;
    private static final CustomerId CUSTOMER_ID = PaymentValidTestData.Customer.CUSTOMER_ID;

    @Mock
    private PaymentReadPort paymentReadPort;

    @Mock
    private PaymentSavePort paymentSavePort;

    @Mock
    private WalletReadPort walletReadPort;

    @Mock
    private WalletSavePort walletSavePort;

    @Mock
    private PaymentSagaEventPort paymentSagaEventPort;

    private AuthorizePaymentUseCaseHandler handler;

    @BeforeEach
    void setUpHandler() {
        handler = new AuthorizePaymentUseCaseHandler(paymentReadPort, paymentSavePort, walletReadPort, walletSavePort,
                paymentSagaEventPort, Clock.fixed(PaymentValidTestData.NOW, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("Bakiye yeterliyse ödeme AUTHORIZED kaydedilir, tutar bloke edilir ve payment.authorized yayınlanır")
    void givenEnoughFunds_whenHandle_thenAuthorizedSavedAndReplied() {
        // Given
        final Wallet wallet = new WalletBuilder()
                .withValidValues()
                .build();

        Mockito.when(paymentReadPort.findById(ORDER_ID)).thenReturn(Optional.empty());
        Mockito.when(walletReadPort.findById(CUSTOMER_ID)).thenReturn(Optional.of(wallet));

        final AuthorizePaymentUseCase useCase = new AuthorizePaymentUseCaseBuilder()
                .withValidValues()
                .build();

        // When
        final Payment payment = handler.handle(useCase);

        // Then
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.AUTHORIZED);
        Mockito.verify(paymentSavePort).create(payment);
        Mockito.verify(walletSavePort).update(wallet);
        assertThat(wallet.getHeld()).isEqualTo(PaymentValidTestData.Order.AMOUNT_MONEY);
        Mockito.verify(paymentSagaEventPort).publishPaymentAuthorized(payment);
        Mockito.verifyNoMoreInteractions(paymentSagaEventPort);
    }

    @Test
    @DisplayName("Cüzdan yoksa DECLINED kaydedilir ve payment.authorize.failed (WALLET_NOT_FOUND) yayınlanır")
    void givenNoWallet_whenHandle_thenDeclinedAndFailureReplied() {
        // Given
        Mockito.when(paymentReadPort.findById(ORDER_ID)).thenReturn(Optional.empty());
        Mockito.when(walletReadPort.findById(CUSTOMER_ID)).thenReturn(Optional.empty());

        final AuthorizePaymentUseCase useCase = new AuthorizePaymentUseCaseBuilder()
                .withValidValues()
                .build();

        // When
        final Payment payment = handler.handle(useCase);

        // Then
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.DECLINED);
        Mockito.verify(paymentSavePort).create(payment);
        Mockito.verifyNoInteractions(walletSavePort);
        Mockito.verify(paymentSagaEventPort).publishPaymentAuthorizeFailed(ORDER_ID, DeclineReason.WALLET_NOT_FOUND);
    }

    @Test
    @DisplayName("Bakiye yetmezse DECLINED kaydedilir, bloke edilmez ve payment.authorize.failed (INSUFFICIENT_FUNDS) yayınlanır")
    void givenNotEnoughFunds_whenHandle_thenDeclinedAndWalletUntouched() {
        // Given
        final Wallet wallet = new WalletBuilder()
                .withValidValues()
                .withBalance("100.00")
                .build();

        Mockito.when(paymentReadPort.findById(ORDER_ID)).thenReturn(Optional.empty());
        Mockito.when(walletReadPort.findById(CUSTOMER_ID)).thenReturn(Optional.of(wallet));

        final AuthorizePaymentUseCase useCase = new AuthorizePaymentUseCaseBuilder()
                .withValidValues()
                .build();

        // When
        final Payment payment = handler.handle(useCase);

        // Then
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.DECLINED);
        assertThat(wallet.getHeld()).isEqualTo(tryAmount("0.00"));
        Mockito.verify(paymentSagaEventPort).publishPaymentAuthorizeFailed(ORDER_ID, DeclineReason.INSUFFICIENT_FUNDS);
    }

    @Test
    @DisplayName("Ödeme zaten varsa (aynı niyet, yeni eventId) hiçbir şey değişmez, cevap yeniden yayınlanır")
    void givenExistingPayment_whenHandle_thenReplyPublishedAgainWithoutChanges() {
        // Given
        final Payment existing = new PaymentBuilder()
                .withValidValues()
                .build();

        Mockito.when(paymentReadPort.findById(ORDER_ID)).thenReturn(Optional.of(existing));

        final AuthorizePaymentUseCase useCase = new AuthorizePaymentUseCaseBuilder()
                .withValidValues()
                .build();

        // When
        handler.handle(useCase);

        // Then
        Mockito.verify(paymentSagaEventPort).publishPaymentAuthorized(existing);
        Mockito.verifyNoInteractions(paymentSavePort, walletReadPort, walletSavePort);
    }

    @Test
    @DisplayName("Void authorize'dan önce geldiyse (kapanış kaydı) cüzdana dokunulmaz, PAYMENT_CLOSED ile reddedilir")
    void givenClosingRecord_whenHandle_thenPaymentClosedWithoutTouchingWallet() {
        // Given
        final Payment closed = new PaymentBuilder()
                .withValidValues()
                .withClosingRecord()
                .build();

        Mockito.when(paymentReadPort.findById(ORDER_ID)).thenReturn(Optional.of(closed));

        final AuthorizePaymentUseCase useCase = new AuthorizePaymentUseCaseBuilder()
                .withValidValues()
                .build();

        // When
        handler.handle(useCase);

        // Then
        Mockito.verify(paymentSagaEventPort).publishPaymentAuthorizeFailed(ORDER_ID, DeclineReason.PAYMENT_CLOSED);
        Mockito.verifyNoInteractions(paymentSavePort, walletReadPort, walletSavePort);
    }
}
