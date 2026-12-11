package com.deveyk.orderflow.payment.adapter.in.web.facade;

import com.deveyk.orderflow.payment.adapter.in.web.response.WalletResponse;

import java.util.UUID;

public interface WalletFacade {

    WalletResponse getWallet(UUID customerId);
}
