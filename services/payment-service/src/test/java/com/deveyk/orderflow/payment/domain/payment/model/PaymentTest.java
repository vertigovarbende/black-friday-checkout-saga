package com.deveyk.orderflow.payment.domain.payment.model;

import com.deveyk.orderflow.payment.domain.payment.exception.InvalidPaymentStateException;
import com.deveyk.orderflow.payment.domain.payment.exception.PaymentErrorCode;
import com.deveyk.orderflow.payment.domain.wallet.model.Wallet;
import com.deveyk.orderflow.payment.testsupport.PaymentValidTestData;
import com.deveyk.orderflow.payment.testsupport.builder.PaymentBuilder;
import com.deveyk.orderflow.payment.testsupport.builder.WalletBuilder;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static com.deveyk.orderflow.payment.testsupport.PaymentValidTestData.LATER;
import static com.deveyk.orderflow.payment.testsupport.PaymentValidTestData.NOW;
import static com.deveyk.orderflow.payment.testsupport.PaymentValidTestData.tryAmount;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaymentTest {

    private static final OrderId ORDER_ID = PaymentValidTestData.Order.ORDER_ID;

    // ---------------------------------------------------------------- request (saga T3)

    @Test
    @DisplayName("Bakiye yeterliyse AUTHORIZED; tutar cüzdanda bloke edilir")
    void givenEnoughFunds_whenRequest_thenAuthorizedAndHeld() {
        // Given
        final Wallet wallet = new WalletBuilder()
                .withValidValues()
                .build();

        // When
        final Payment payment = Payment.request(ORDER_ID, PaymentValidTestData.Customer.CUSTOMER_ID, tryAmount("514.80"), wallet, NOW);

        // Then
        assertThat(payment.getId()).isEqualTo(ORDER_ID);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.AUTHORIZED);
        assertThat(payment.getDeclineReason()).isEmpty();
        assertThat(payment.getCreatedAt()).isEqualTo(NOW);
        assertThat(payment.holdsFunds()).isTrue();
        assertThat(wallet.getHeld()).isEqualTo(tryAmount("514.80"));
    }

    @Test
    @DisplayName("Cüzdan yoksa WALLET_NOT_FOUND ile DECLINED")
    void givenNoWallet_whenRequest_thenDeclinedWalletNotFound() {
        // When
        final Payment payment = Payment.request(ORDER_ID, PaymentValidTestData.Customer.CUSTOMER_ID, tryAmount("514.80"), null, NOW);

        // Then
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.DECLINED);
        assertThat(payment.getDeclineReason()).contains(DeclineReason.WALLET_NOT_FOUND);
        assertThat(payment.holdsFunds()).isFalse();
    }

    @Test
    @DisplayName("Kullanılabilir bakiye yetmezse INSUFFICIENT_FUNDS ile DECLINED; cüzdana dokunulmaz")
    void givenNotEnoughFunds_whenRequest_thenDeclinedAndWalletUntouched() {
        // Given
        final Wallet wallet = new WalletBuilder()
                .withValidValues()
                .withHeld("600.00")
                .build();

        // When
        final Payment payment = Payment.request(ORDER_ID, PaymentValidTestData.Customer.CUSTOMER_ID, tryAmount("514.80"), wallet, NOW);

        // Then
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.DECLINED);
        assertThat(payment.getDeclineReason()).contains(DeclineReason.INSUFFICIENT_FUNDS);
        assertThat(wallet.getHeld()).isEqualTo(tryAmount("600.00"));
    }

    @Test
    @DisplayName("Başka müşterinin cüzdanıyla ödeme açılamaz")
    void givenOtherCustomersWallet_whenRequest_thenWalletOwnerMismatch() {
        // Given
        final Wallet wallet = new WalletBuilder()
                .withValidValues()
                .withId(PaymentValidTestData.OtherCustomer.CUSTOMER_ID)
                .build();

        // When / Then
        assertThatThrownBy(() -> Payment.request(ORDER_ID, PaymentValidTestData.Customer.CUSTOMER_ID, tryAmount("514.80"), wallet, NOW))
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(PaymentErrorCode.WALLET_OWNER_MISMATCH));
    }

    @Test
    @DisplayName("Sıfır tutarlı ödeme istenemez")
    void givenZeroAmount_whenRequest_thenRejected() {
        // When / Then
        assertThatThrownBy(() -> Payment.request(ORDER_ID, PaymentValidTestData.Customer.CUSTOMER_ID, tryAmount("0.00"), null, NOW))
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(PaymentErrorCode.PAYMENT_AMOUNT_MUST_BE_POSITIVE));
    }

    // ---------------------------------------------------------------- authorize isteğinin cevabı (durum koruması)

    @ParameterizedTest(name = "{0}")
    @EnumSource(value = PaymentStatus.class, names = {"AUTHORIZED", "CAPTURED"})
    @DisplayName("AUTHORIZED ve CAPTURED ödemeye gelen authorize'ın cevabı payment.authorized'dır")
    void givenHeldOrCaptured_whenDeclineOfAuthorizeRequest_thenEmpty(final PaymentStatus status) {
        // Given
        final Payment payment = new PaymentBuilder()
                .withValidValues()
                .withStatus(status)
                .build();

        // When / Then
        assertThat(payment.declineOfAuthorizeRequest()).isEmpty();
    }

    @Test
    @DisplayName("DECLINED ödemeye gelen authorize kendi ret sebebiyle cevaplanır")
    void givenDeclined_whenDeclineOfAuthorizeRequest_thenOwnReason() {
        // Given
        final Payment payment = new PaymentBuilder()
                .withValidValues()
                .withDecline(DeclineReason.INSUFFICIENT_FUNDS)
                .build();

        // When / Then
        assertThat(payment.declineOfAuthorizeRequest()).contains(DeclineReason.INSUFFICIENT_FUNDS);
    }

    @Test
    @DisplayName("Kapanış kaydı: müşterisiz, tutarsız VOIDED; sonra gelen authorize PAYMENT_CLOSED alır")
    void givenClosingRecord_whenDeclineOfAuthorizeRequest_thenPaymentClosed() {
        // When
        final Payment closed = Payment.closed(ORDER_ID, NOW);

        // Then
        assertThat(closed.getStatus()).isEqualTo(PaymentStatus.VOIDED);
        assertThat(closed.isClosingRecord()).isTrue();
        assertThat(closed.getCustomerId()).isNull();
        assertThat(closed.declineOfAuthorizeRequest()).contains(DeclineReason.PAYMENT_CLOSED);
    }

    // ---------------------------------------------------------------- capture (saga T4)

    @Test
    @DisplayName("AUTHORIZED ödeme capture edilir: CAPTURED, bloke bakiyeden düşer")
    void givenAuthorized_whenCapture_thenCapturedAndWalletCharged() {
        // Given
        final Payment payment = new PaymentBuilder()
                .withValidValues()
                .build();

        final Wallet wallet = new WalletBuilder()
                .withValidValues()
                .withHeld("514.80")
                .build();

        // When
        final boolean changed = payment.capture(wallet, LATER);

        // Then
        assertThat(changed).isTrue();
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.CAPTURED);
        assertThat(payment.getLastModifiedAt()).isEqualTo(LATER);
        assertThat(wallet.getHeld()).isEqualTo(tryAmount("0.00"));
        assertThat(wallet.getBalance()).isEqualTo(tryAmount("485.20"));
    }

    @Test
    @DisplayName("Zaten CAPTURED ödeme için capture bir şey değiştirmez (cevap yeniden yayınlanır)")
    void givenCaptured_whenCapture_thenNothingChanges() {
        // Given
        final Payment payment = new PaymentBuilder()
                .withValidValues()
                .withStatus(PaymentStatus.CAPTURED)
                .build();

        // When / Then
        assertThat(payment.capture(null, LATER)).isFalse();
        assertThat(payment.getLastModifiedAt()).isEqualTo(NOW);
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(value = PaymentStatus.class, names = {"VOIDED", "DECLINED"})
    @DisplayName("VOIDED ve DECLINED ödeme capture edilemez: InvalidPaymentStateException (DLT)")
    void givenNotHeld_whenCapture_thenInvalidState(final PaymentStatus status) {
        // Given
        final PaymentBuilder builder = new PaymentBuilder()
                .withValidValues();

        final Payment payment = (status == PaymentStatus.DECLINED ? builder.withDecline(DeclineReason.INSUFFICIENT_FUNDS) : builder.withStatus(status)).build();

        // When / Then
        assertThatThrownBy(() -> payment.capture(null, LATER)).isInstanceOf(InvalidPaymentStateException.class);
    }

    @Test
    @DisplayName("Blokesi olan ödeme cüzdansız capture edilemez; durumu değişmez")
    void givenAuthorizedWithoutWallet_whenCapture_thenWalletRequiredAndUnchanged() {
        // Given
        final Payment payment = new PaymentBuilder()
                .withValidValues()
                .build();

        // When / Then
        assertThatThrownBy(() -> payment.capture(null, LATER))
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(PaymentErrorCode.WALLET_REQUIRED));
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.AUTHORIZED);
    }

    // ---------------------------------------------------------------- void (telafi C3)

    @Test
    @DisplayName("AUTHORIZED ödeme void edilir: VOIDED, bloke kalkar")
    void givenAuthorized_whenVoidHold_thenVoidedAndHoldReleased() {
        // Given
        final Payment payment = new PaymentBuilder()
                .withValidValues()
                .build();

        final Wallet wallet = new WalletBuilder()
                .withValidValues()
                .withHeld("514.80")
                .build();

        // When
        final boolean changed = payment.voidHold(wallet, LATER);

        // Then
        assertThat(changed).isTrue();
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.VOIDED);
        assertThat(payment.getLastModifiedAt()).isEqualTo(LATER);
        assertThat(wallet.getHeld()).isEqualTo(tryAmount("0.00"));
        assertThat(wallet.getBalance()).isEqualTo(tryAmount("1000.00"));
    }

    @Test
    @DisplayName("Blokesi olmayan ödeme (VOIDED, DECLINED, kapanış kaydı) için void hedefi zaten sağlanmıştır")
    void givenNoHold_whenVoidHold_thenNothingChanges() {
        // Given
        final Payment voided = new PaymentBuilder()
                .withValidValues()
                .withStatus(PaymentStatus.VOIDED)
                .build();

        final Payment declined = new PaymentBuilder()
                .withValidValues()
                .withDecline(DeclineReason.WALLET_NOT_FOUND)
                .build();

        // When / Then
        assertThat(voided.voidHold(null, LATER)).isFalse();
        assertThat(declined.voidHold(null, LATER)).isFalse();
        assertThat(Payment.closed(ORDER_ID, NOW).voidHold(null, LATER)).isFalse();
    }

    @Test
    @DisplayName("CAPTURED ödeme void edilemez: InvalidPaymentStateException (DLT)")
    void givenCaptured_whenVoidHold_thenInvalidState() {
        // Given
        final Payment payment = new PaymentBuilder()
                .withValidValues()
                .withStatus(PaymentStatus.CAPTURED)
                .build();

        // When / Then
        assertThatThrownBy(() -> payment.voidHold(null, LATER)).isInstanceOf(InvalidPaymentStateException.class);
    }

    // ---------------------------------------------------------------- rehydrate kuralları

    @Test
    @DisplayName("Müşterisiz, tutarsız kayıt sadece VOIDED olabilir")
    void givenClosingRecordNotVoided_whenRehydrate_thenClosingRecordMismatch() {
        // When / Then
        assertThatThrownBy(() -> new PaymentBuilder()
                        .withValidValues()
                        .withClosingRecord()
                        .withStatus(PaymentStatus.AUTHORIZED)
                        .build())
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(PaymentErrorCode.CLOSING_RECORD_MISMATCH));
    }

    @Test
    @DisplayName("DECLINED ödemenin saklanan bir sebebi olmalı; PAYMENT_CLOSED saklanmaz")
    void givenDeclinedWithoutStoredReason_whenRehydrate_thenDeclineReasonRequired() {
        // When / Then
        assertThatThrownBy(() -> new PaymentBuilder()
                        .withValidValues()
                        .withStatus(PaymentStatus.DECLINED)
                        .build())
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(PaymentErrorCode.DECLINE_REASON_REQUIRED));

        assertThatThrownBy(() -> new PaymentBuilder()
                        .withValidValues()
                        .withDecline(DeclineReason.PAYMENT_CLOSED)
                        .build())
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(PaymentErrorCode.DECLINE_REASON_REQUIRED));
    }

    @Test
    @DisplayName("DECLINED olmayan ödemenin ret sebebi olamaz")
    void givenAuthorizedWithReason_whenRehydrate_thenDeclineReasonNotAllowed() {
        // When / Then
        assertThatThrownBy(() -> new PaymentBuilder()
                        .withValidValues()
                        .withDeclineReason(DeclineReason.INSUFFICIENT_FUNDS)
                        .build())
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(PaymentErrorCode.DECLINE_REASON_NOT_ALLOWED));
    }
}
