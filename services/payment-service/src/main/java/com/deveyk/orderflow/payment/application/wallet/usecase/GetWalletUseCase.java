package com.deveyk.orderflow.payment.application.wallet.usecase;

import com.deveyk.orderflow.payment.domain.common.model.CustomerId;
import com.deveyk.orderflow.payment.domain.wallet.exception.WalletErrorCode;
import com.deveyk.orderflow.shared.application.UseCase;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;

public record GetWalletUseCase(CustomerId customerId) implements UseCase {

    public GetWalletUseCase {

        if (customerId == null) {
            throw new DomainValidationException(WalletErrorCode.WALLET_ID_REQUIRED);
        }

    }
}
