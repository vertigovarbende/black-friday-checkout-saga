package com.deveyk.orderflow.payment.adapter.in.web.mapper;

import com.deveyk.orderflow.payment.adapter.in.web.response.MoneyResponse;
import com.deveyk.orderflow.payment.adapter.in.web.response.WalletResponse;
import com.deveyk.orderflow.payment.domain.common.model.Money;
import com.deveyk.orderflow.payment.domain.wallet.model.Wallet;

public final class WalletToResponseMapper {

    private WalletToResponseMapper() {
    }

    public static WalletResponse toWalletResponse(final Wallet wallet) {
        return WalletResponse.builder()
                .customerId(wallet.getId().value())
                .balance(toMoneyResponse(wallet.getBalance()))
                .held(toMoneyResponse(wallet.getHeld()))
                .available(toMoneyResponse(wallet.available()))
                .build();
    }

    private static MoneyResponse toMoneyResponse(final Money money) {
        return MoneyResponse.builder()
                .amount(money.amount().toPlainString())
                .currency(money.currency().getCurrencyCode())
                .build();
    }
}
