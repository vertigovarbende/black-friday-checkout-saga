package com.deveyk.orderflow.payment.adapter.in.web.facade.impl;

import com.deveyk.orderflow.payment.adapter.in.web.facade.WalletFacade;
import com.deveyk.orderflow.payment.adapter.in.web.mapper.WalletRequestToUseCaseMapper;
import com.deveyk.orderflow.payment.adapter.in.web.mapper.WalletToResponseMapper;
import com.deveyk.orderflow.payment.adapter.in.web.response.WalletResponse;
import com.deveyk.orderflow.payment.application.wallet.usecase.GetWalletUseCase;
import com.deveyk.orderflow.payment.domain.wallet.model.Wallet;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@RequiredArgsConstructor
class WalletFacadeImpl implements WalletFacade {

    private final UseCaseHandler<Wallet, GetWalletUseCase> getWalletUseCaseHandler;

    @Override
    public WalletResponse getWallet(final UUID customerId) {
        return WalletToResponseMapper.toWalletResponse(getWalletUseCaseHandler.handle(WalletRequestToUseCaseMapper.toGetWalletUseCase(customerId)));
    }
}
