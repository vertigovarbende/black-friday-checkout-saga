package com.deveyk.orderflow.payment.domain.wallet.model;

import com.deveyk.orderflow.payment.domain.common.model.CustomerId;
import com.deveyk.orderflow.payment.domain.common.model.Money;
import com.deveyk.orderflow.payment.domain.wallet.exception.InsufficientFundsException;
import com.deveyk.orderflow.payment.domain.wallet.exception.WalletErrorCode;
import com.deveyk.orderflow.shared.domain.AggregateRoot;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;
import lombok.Builder;
import lombok.Getter;

// Müşterinin cüzdanı; kimliği müşterinin kimliğidir. Kullanılabilir = balance − held, değişmez 0 ≤ held ≤ balance.
// Product'ın onHand / reserved'ı ile aynı model: authorize bloke eder, void blokeyi kaldırır, capture tahsil eder.
@Getter
public class Wallet extends AggregateRoot<CustomerId> {

    private final CustomerId id;
    private Money balance;
    private Money held;

    @Builder(builderMethodName = "rehydrate", builderClassName = "Rehydrator")
    private Wallet(final CustomerId id, final Money balance, final Money held, final long version) {

        if (id == null) {
            throw new DomainValidationException(WalletErrorCode.WALLET_ID_REQUIRED);
        }

        if (balance == null || held == null) {
            throw new DomainValidationException(WalletErrorCode.BALANCE_REQUIRED);
        }

        if (!balance.isAtLeast(held)) {
            throw new DomainValidationException(WalletErrorCode.HELD_EXCEEDS_BALANCE, id.value().toString(),
                    held.amount().toPlainString(), balance.amount().toPlainString());
        }

        this.id = id;
        this.balance = balance;
        this.held = held;
        restoreVersion(version);
    }

    public Money available() {
        return balance.minus(held);
    }

    // Farklı para birimi CURRENCY_MISMATCH (validation → DLT); ret sebebi değildir.
    public boolean canHold(final Money amount) {
        return available().isAtLeast(amount);
    }

    // Saga T3.
    public void hold(final Money amount) {

        requirePositive(amount);

        if (!canHold(amount)) {
            throw new InsufficientFundsException(id, available(), amount);
        }

        held = held.plus(amount);
    }

    // Telafi C3: bloke kalkar, tutar kullanılabilire döner.
    public void releaseHold(final Money amount) {
        requireHeld(amount);
        held = held.minus(amount);
    }

    // Saga T4: bloke edilen tutar bakiyeden düşer.
    public void capture(final Money amount) {
        requireHeld(amount);
        held = held.minus(amount);
        balance = balance.minus(amount);
    }

    private void requireHeld(final Money amount) {

        requirePositive(amount);

        if (!held.isAtLeast(amount)) {
            throw new DomainValidationException(WalletErrorCode.HELD_AMOUNT_INSUFFICIENT, id.value().toString(),
                    held.amount().toPlainString(), amount.amount().toPlainString());
        }
    }

    private static void requirePositive(final Money amount) {
        if (amount == null || !amount.isPositive()) {
            throw new DomainValidationException(WalletErrorCode.HOLD_AMOUNT_MUST_BE_POSITIVE);
        }
    }
}
