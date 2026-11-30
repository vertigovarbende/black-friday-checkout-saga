package com.deveyk.orderflow.payment.adapter.out.persistence.wallet;

import com.deveyk.orderflow.payment.domain.common.model.CustomerId;
import com.deveyk.orderflow.payment.domain.common.model.Money;
import com.deveyk.orderflow.payment.domain.wallet.model.Wallet;

import java.util.Currency;

final class WalletEntityToDomainMapper {

    private WalletEntityToDomainMapper() {
    }

    static Wallet toDomain(final WalletEntity entity) {
        final Currency currency = Currency.getInstance(entity.getCurrency());
        return Wallet.rehydrate()
                .id(new CustomerId(entity.getId()))
                .balance(new Money(entity.getBalance(), currency))
                .held(new Money(entity.getHeld(), currency))
                .version(entity.getVersion())
                .build();
    }
}
