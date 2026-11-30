package com.deveyk.orderflow.payment.testsupport.builder;

import com.deveyk.orderflow.payment.domain.common.model.CustomerId;
import com.deveyk.orderflow.payment.domain.common.model.Money;
import com.deveyk.orderflow.payment.domain.wallet.model.Wallet;
import com.deveyk.orderflow.payment.testsupport.PaymentValidTestData;
import com.deveyk.orderflow.shared.testsupport.TestDataBuilder;

public class WalletBuilder implements TestDataBuilder<Wallet> {

    private CustomerId id;
    private Money balance;
    private Money held;
    private long version;

    // Müşterinin cüzdanı: 1000.00 TRY, bloke yok
    public WalletBuilder withValidValues() {
        this.id = PaymentValidTestData.Customer.CUSTOMER_ID;
        this.balance = PaymentValidTestData.Customer.BALANCE_MONEY;
        this.held = Money.zero(PaymentValidTestData.TRY);
        this.version = 0L;
        return this;
    }

    public WalletBuilder withId(final CustomerId id) {
        this.id = id;
        return this;
    }

    public WalletBuilder withBalance(final String amount) {
        this.balance = PaymentValidTestData.tryAmount(amount);
        return this;
    }

    public WalletBuilder withBalance(final Money balance) {
        this.balance = balance;
        return this;
    }

    public WalletBuilder withHeld(final String amount) {
        this.held = PaymentValidTestData.tryAmount(amount);
        return this;
    }

    public WalletBuilder withHeld(final Money held) {
        this.held = held;
        return this;
    }

    public WalletBuilder withVersion(final long version) {
        this.version = version;
        return this;
    }

    @Override
    public Wallet build() {
        return Wallet.rehydrate()
                .id(this.id)
                .balance(this.balance)
                .held(this.held)
                .version(this.version)
                .build();
    }
}
