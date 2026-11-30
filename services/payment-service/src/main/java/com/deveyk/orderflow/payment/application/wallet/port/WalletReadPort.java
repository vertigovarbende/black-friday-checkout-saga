package com.deveyk.orderflow.payment.application.wallet.port;

import com.deveyk.orderflow.payment.domain.common.model.CustomerId;
import com.deveyk.orderflow.payment.domain.wallet.model.Wallet;

import java.util.Optional;

public interface WalletReadPort {

    Optional<Wallet> findById(CustomerId customerId);
}
