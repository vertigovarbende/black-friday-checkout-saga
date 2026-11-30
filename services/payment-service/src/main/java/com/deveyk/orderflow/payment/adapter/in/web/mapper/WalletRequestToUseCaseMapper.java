package com.deveyk.orderflow.payment.adapter.in.web.mapper;

import com.deveyk.orderflow.payment.application.wallet.usecase.GetWalletUseCase;
import com.deveyk.orderflow.payment.domain.common.model.CustomerId;

import java.util.UUID;

public final class WalletRequestToUseCaseMapper {

    private WalletRequestToUseCaseMapper() {
    }

    public static GetWalletUseCase toGetWalletUseCase(final UUID customerId) {
        return new GetWalletUseCase(new CustomerId(customerId));
    }
}
