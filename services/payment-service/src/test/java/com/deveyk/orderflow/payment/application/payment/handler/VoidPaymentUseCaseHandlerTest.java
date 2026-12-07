package com.deveyk.orderflow.payment.application.payment.handler;

import com.deveyk.orderflow.payment.application.payment.port.PaymentReadPort;
import com.deveyk.orderflow.payment.application.payment.port.PaymentSagaEventPort;
import com.deveyk.orderflow.payment.application.payment.port.PaymentSavePort;
import com.deveyk.orderflow.payment.application.payment.usecase.VoidPaymentUseCase;
import com.deveyk.orderflow.payment.application.wallet.port.WalletReadPort;
import com.deveyk.orderflow.payment.application.wallet.port.WalletSavePort;
import com.deveyk.orderflow.payment.domain.common.model.CustomerId;
import com.deveyk.orderflow.payment.domain.payment.exception.InvalidPaymentStateException;
import com.deveyk.orderflow.payment.domain.payment.model.DeclineReason;
import com.deveyk.orderflow.payment.domain.payment.model.OrderId;
import com.deveyk.orderflow.payment.domain.payment.model.Payment;
import com.deveyk.orderflow.payment.domain.payment.model.PaymentStatus;
import com.deveyk.orderflow.payment.domain.wallet.model.Wallet;
import com.deveyk.orderflow.payment.testsupport.PaymentValidTestData;
import com.deveyk.orderflow.payment.testsupport.builder.PaymentBuilder;
import com.deveyk.orderflow.payment.testsupport.builder.WalletBuilder;
import com.deveyk.orderflow.shared.testsupport.OrderflowUnitTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Mockito;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.Optional;

import static com.deveyk.orderflow.payment.testsupport.PaymentValidTestData.tryAmount;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VoidPaymentUseCaseHandlerTest extends OrderflowUnitTest {

    private static final OrderId ORDER_ID = PaymentValidTestData.Order.ORDER_ID;
    private static final CustomerId CUSTOMER_ID = PaymentValidTestData.Customer.CUSTOMER_ID;
    private static final VoidPaymentUseCase USE_CASE = new VoidPaymentUseCase(ORDER_ID);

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

    private VoidPaymentUseCaseHandler handler;

    @BeforeEach
    void setUpHandler() {
        handler = new VoidPaymentUseCaseHandler(paymentReadPort, paymentSavePort, walletReadPort, walletSavePort,
                paymentSagaEventPort, Clock.fixed(PaymentValidTestData.LATER, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("AUTHORIZED ödeme void edilir, bloke kalkar, ikisi de kaydedilir, payment.voided yayınlanır")
    void givenAuthorized_whenHandle_thenVoidedSavedAndReplied() {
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
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.VOIDED);
        assertThat(wallet.getHeld()).isEqualTo(tryAmount("0.00"));
        Mockito.verify(paymentSavePort).update(payment);
        Mockito.verify(walletSavePort).update(wallet);
        Mockito.verify(paymentSagaEventPort).publishPaymentVoided(payment);
    }

    @Test
    @DisplayName("Ödeme yoksa (authorize'dan önce gelen void) kapanış kaydı açılır ve payment.voided yayınlanır")
    void givenNoPayment_whenHandle_thenClosingRecordCreatedAndReplied() {
        // Given
        Mockito.when(paymentReadPort.findById(ORDER_ID)).thenReturn(Optional.empty());

        // When
        handler.handle(USE_CASE);

        // Then
        final ArgumentCaptor<Payment> created = ArgumentCaptor.forClass(Payment.class);
        Mockito.verify(paymentSavePort).create(created.capture());
        assertThat(created.getValue().isClosingRecord()).isTrue();
        assertThat(created.getValue().getStatus()).isEqualTo(PaymentStatus.VOIDED);
        Mockito.verify(paymentSagaEventPort).publishPaymentVoided(created.getValue());
        Mockito.verifyNoInteractions(walletReadPort, walletSavePort);
    }

    @Test
    @DisplayName("DECLINED ödemenin blokesi yok: cüzdan okunmaz, bir şey kaydedilmez, payment.voided yayınlanır")
    void givenDeclined_whenHandle_thenReplyWithoutChanges() {
        // Given
        final Payment payment = new PaymentBuilder()
                .withValidValues()
                .withDecline(DeclineReason.INSUFFICIENT_FUNDS)
                .build();

        Mockito.when(paymentReadPort.findById(ORDER_ID)).thenReturn(Optional.of(payment));

        // When
        handler.handle(USE_CASE);

        // Then
        Mockito.verify(paymentSagaEventPort).publishPaymentVoided(payment);
        Mockito.verifyNoInteractions(paymentSavePort, walletReadPort, walletSavePort);
    }

    @Test
    @DisplayName("CAPTURED ödeme void edilemez: InvalidPaymentStateException, cevap yok")
    void givenCaptured_whenHandle_thenInvalidStateAndNoReply() {
        // Given
        final Payment captured = new PaymentBuilder()
                .withValidValues()
                .withStatus(PaymentStatus.CAPTURED)
                .build();

        Mockito.when(paymentReadPort.findById(ORDER_ID)).thenReturn(Optional.of(captured));

        // When / Then
        assertThatThrownBy(() -> handler.handle(USE_CASE)).isInstanceOf(InvalidPaymentStateException.class);
        Mockito.verifyNoInteractions(walletReadPort, paymentSavePort, paymentSagaEventPort);
    }
}
