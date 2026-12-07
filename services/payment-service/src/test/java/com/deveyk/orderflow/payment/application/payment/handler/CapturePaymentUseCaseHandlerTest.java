package com.deveyk.orderflow.payment.application.payment.handler;

import com.deveyk.orderflow.payment.application.payment.port.PaymentReadPort;
import com.deveyk.orderflow.payment.application.payment.port.PaymentSagaEventPort;
import com.deveyk.orderflow.payment.application.payment.port.PaymentSavePort;
import com.deveyk.orderflow.payment.application.payment.usecase.CapturePaymentUseCase;
import com.deveyk.orderflow.payment.application.wallet.port.WalletReadPort;
import com.deveyk.orderflow.payment.application.wallet.port.WalletSavePort;
import com.deveyk.orderflow.payment.domain.common.model.CustomerId;
import com.deveyk.orderflow.payment.domain.payment.exception.InvalidPaymentStateException;
import com.deveyk.orderflow.payment.domain.payment.exception.PaymentNotFoundException;
import com.deveyk.orderflow.payment.domain.payment.model.OrderId;
import com.deveyk.orderflow.payment.domain.payment.model.Payment;
import com.deveyk.orderflow.payment.domain.payment.model.PaymentStatus;
import com.deveyk.orderflow.payment.domain.wallet.exception.WalletNotFoundException;
import com.deveyk.orderflow.payment.domain.wallet.model.Wallet;
import com.deveyk.orderflow.payment.testsupport.PaymentValidTestData;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CapturePaymentUseCaseHandlerTest extends OrderflowUnitTest {

    private static final OrderId ORDER_ID = PaymentValidTestData.Order.ORDER_ID;
    private static final CustomerId CUSTOMER_ID = PaymentValidTestData.Customer.CUSTOMER_ID;
    private static final CapturePaymentUseCase USE_CASE = new CapturePaymentUseCase(ORDER_ID);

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

    private CapturePaymentUseCaseHandler handler;

    @BeforeEach
    void setUpHandler() {
        handler = new CapturePaymentUseCaseHandler(paymentReadPort, paymentSavePort, walletReadPort, walletSavePort,
                paymentSagaEventPort, Clock.fixed(PaymentValidTestData.LATER, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("AUTHORIZED ödeme capture edilir, ödeme ve cüzdan kaydedilir, payment.captured yayınlanır")
    void givenAuthorized_whenHandle_thenCapturedSavedAndReplied() {
        // Given
        final Payment payment = new PaymentBuilder()
                .withValidValues()
                .build();

        final Wallet wallet = new WalletBuilder()
                .withValidValues()
                .withHeld("514.80")
                .build();

        Mockito.when(paymentReadPort.findById(ORDER_ID)).thenReturn(Optional.of(payment));
        Mockito.when(walletReadPort.findById(CUSTOMER_ID)).thenReturn(Optional.of(wallet));

        // When
        handler.handle(USE_CASE);

        // Then
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.CAPTURED);
        assertThat(wallet.getBalance()).isEqualTo(tryAmount("485.20"));
        Mockito.verify(paymentSavePort).update(payment);
        Mockito.verify(walletSavePort).update(wallet);
        Mockito.verify(paymentSagaEventPort).publishPaymentCaptured(payment);
    }

    @Test
    @DisplayName("Zaten CAPTURED ise cüzdan okunmaz, bir şey kaydedilmez, cevap yeniden yayınlanır")
    void givenCaptured_whenHandle_thenReplyPublishedAgainWithoutChanges() {
        // Given
        final Payment payment = new PaymentBuilder()
                .withValidValues()
                .withStatus(PaymentStatus.CAPTURED)
                .build();

        Mockito.when(paymentReadPort.findById(ORDER_ID)).thenReturn(Optional.of(payment));

        // When
        handler.handle(USE_CASE);

        // Then
        Mockito.verify(paymentSagaEventPort).publishPaymentCaptured(payment);
        Mockito.verifyNoInteractions(paymentSavePort, walletReadPort, walletSavePort);
    }

    @Test
    @DisplayName("Ödeme yoksa PaymentNotFoundException (kısa retry → DLT)")
    void givenNoPayment_whenHandle_thenNotFound() {
        // Given
        Mockito.when(paymentReadPort.findById(ORDER_ID)).thenReturn(Optional.empty());

        // When / Then
        assertThatThrownBy(() -> handler.handle(USE_CASE)).isInstanceOf(PaymentNotFoundException.class);
        Mockito.verifyNoInteractions(paymentSagaEventPort);
    }

    @Test
    @DisplayName("VOIDED ödeme capture edilemez: InvalidPaymentStateException, cevap yok")
    void givenVoided_whenHandle_thenInvalidStateAndNoReply() {
        // Given
        final Payment voided = new PaymentBuilder()
                .withValidValues()
                .withStatus(PaymentStatus.VOIDED)
                .build();

        Mockito.when(paymentReadPort.findById(ORDER_ID)).thenReturn(Optional.of(voided));

        // When / Then
        assertThatThrownBy(() -> handler.handle(USE_CASE)).isInstanceOf(InvalidPaymentStateException.class);
        Mockito.verifyNoInteractions(walletReadPort, paymentSavePort, paymentSagaEventPort);
    }

    @Test
    @DisplayName("Blokesi olan ödemenin cüzdanı yoksa WalletNotFoundException")
    void givenAuthorizedWithoutWallet_whenHandle_thenWalletNotFound() {
        // Given
        final Payment authorized = new PaymentBuilder()
                .withValidValues()
                .build();

        Mockito.when(paymentReadPort.findById(ORDER_ID)).thenReturn(Optional.of(authorized));
        Mockito.when(walletReadPort.findById(CUSTOMER_ID)).thenReturn(Optional.empty());

        // When / Then
        assertThatThrownBy(() -> handler.handle(USE_CASE)).isInstanceOf(WalletNotFoundException.class);
        Mockito.verifyNoInteractions(paymentSavePort, paymentSagaEventPort);
    }
}
