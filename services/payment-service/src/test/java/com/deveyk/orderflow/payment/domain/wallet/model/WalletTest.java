package com.deveyk.orderflow.payment.domain.wallet.model;

import com.deveyk.orderflow.payment.domain.common.exception.CommonDomainErrorCode;
import com.deveyk.orderflow.payment.domain.common.model.Money;
import com.deveyk.orderflow.payment.domain.wallet.exception.InsufficientFundsException;
import com.deveyk.orderflow.payment.domain.wallet.exception.WalletErrorCode;
import com.deveyk.orderflow.payment.testsupport.builder.WalletBuilder;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Currency;

import static com.deveyk.orderflow.payment.testsupport.PaymentValidTestData.tryAmount;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WalletTest {

    @Test
    @DisplayName("Kullanılabilir bakiye = bakiye − bloke")
    void givenHeldAmount_whenAvailable_thenBalanceMinusHeld() {
        // Given
        final Wallet wallet = new WalletBuilder()
                .withValidValues()
                .withBalance("1000.00")
                .withHeld("300.00")
                .build();

        // When / Then
        assertThat(wallet.available()).isEqualTo(tryAmount("700.00"));
        assertThat(wallet.canHold(tryAmount("700.00"))).isTrue();
        assertThat(wallet.canHold(tryAmount("700.01"))).isFalse();
    }

    @Test
    @DisplayName("Bloke kullanılabilirden düşer, bakiye değişmez")
    void givenEnoughFunds_whenHold_thenHeldIncreases() {
        // Given
        final Wallet wallet = new WalletBuilder()
                .withValidValues()
                .build();

        // When
        wallet.hold(tryAmount("514.80"));

        // Then
        assertThat(wallet.getHeld()).isEqualTo(tryAmount("514.80"));
        assertThat(wallet.getBalance()).isEqualTo(tryAmount("1000.00"));
        assertThat(wallet.available()).isEqualTo(tryAmount("485.20"));
    }

    @Test
    @DisplayName("Kullanılabilirden fazla bloke değişmezi bozar: InsufficientFundsException (saga'da bu DECLINED'dır)")
    void givenNotEnoughFunds_whenHold_thenInsufficientFunds() {
        // Given
        final Wallet wallet = new WalletBuilder()
                .withValidValues()
                .withHeld("900.00")
                .build();

        // When / Then
        assertThatThrownBy(() -> wallet.hold(tryAmount("100.01")))
                .isInstanceOfSatisfying(InsufficientFundsException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(WalletErrorCode.INSUFFICIENT_FUNDS));
        assertThat(wallet.getHeld()).isEqualTo(tryAmount("900.00"));
    }

    @Test
    @DisplayName("Bloke kaldırılınca tutar kullanılabilire döner")
    void givenHeldAmount_whenReleaseHold_thenHeldDecreases() {
        // Given
        final Wallet wallet = new WalletBuilder()
                .withValidValues()
                .withHeld("514.80")
                .build();

        // When
        wallet.releaseHold(tryAmount("514.80"));

        // Then
        assertThat(wallet.getHeld()).isEqualTo(tryAmount("0.00"));
        assertThat(wallet.getBalance()).isEqualTo(tryAmount("1000.00"));
    }

    @Test
    @DisplayName("Capture bloke edilen tutarı bakiyeden düşer")
    void givenHeldAmount_whenCapture_thenBalanceAndHeldDecrease() {
        // Given
        final Wallet wallet = new WalletBuilder()
                .withValidValues()
                .withHeld("514.80")
                .build();

        // When
        wallet.capture(tryAmount("514.80"));

        // Then
        assertThat(wallet.getHeld()).isEqualTo(tryAmount("0.00"));
        assertThat(wallet.getBalance()).isEqualTo(tryAmount("485.20"));
    }

    @Test
    @DisplayName("Bloke edilenden fazlası kaldırılamaz ya da tahsil edilemez")
    void givenLessHeld_whenReleaseOrCapture_thenHeldAmountInsufficient() {
        // Given
        final Wallet wallet = new WalletBuilder()
                .withValidValues()
                .withHeld("100.00")
                .build();

        // When / Then
        assertThatThrownBy(() -> wallet.releaseHold(tryAmount("100.01")))
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(WalletErrorCode.HELD_AMOUNT_INSUFFICIENT));
        assertThatThrownBy(() -> wallet.capture(tryAmount("100.01")))
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(WalletErrorCode.HELD_AMOUNT_INSUFFICIENT));
    }

    @Test
    @DisplayName("Sıfır tutar bloke edilemez")
    void givenZeroAmount_whenHold_thenRejected() {
        // Given
        final Wallet wallet = new WalletBuilder()
                .withValidValues()
                .build();

        // When / Then
        assertThatThrownBy(() -> wallet.hold(tryAmount("0.00")))
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(WalletErrorCode.HOLD_AMOUNT_MUST_BE_POSITIVE));
    }

    @Test
    @DisplayName("Cüzdanın para biriminden farklı tutar CURRENCY_MISMATCH olur (ret sebebi değil, DLT)")
    void givenOtherCurrency_whenCanHold_thenCurrencyMismatch() {
        // Given
        final Wallet wallet = new WalletBuilder()
                .withValidValues()
                .build();

        // When / Then
        assertThatThrownBy(() -> wallet.canHold(new Money(BigDecimal.TEN, Currency.getInstance("EUR"))))
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(CommonDomainErrorCode.CURRENCY_MISMATCH));
    }

    @Test
    @DisplayName("Bloke bakiyeden büyük olamaz")
    void givenHeldAboveBalance_whenRehydrate_thenRejected() {
        // When / Then
        assertThatThrownBy(() -> new WalletBuilder()
                        .withValidValues()
                        .withBalance("100.00")
                        .withHeld("100.01")
                        .build())
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(WalletErrorCode.HELD_EXCEEDS_BALANCE));
    }
}
