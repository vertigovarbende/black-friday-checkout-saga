package com.deveyk.orderflow.payment.application.wallet.handler;

import com.deveyk.orderflow.payment.application.wallet.port.WalletReadPort;
import com.deveyk.orderflow.payment.application.wallet.usecase.GetWalletUseCase;
import com.deveyk.orderflow.payment.domain.wallet.exception.WalletNotFoundException;
import com.deveyk.orderflow.payment.domain.wallet.model.Wallet;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class GetWalletUseCaseHandler implements UseCaseHandler<Wallet, GetWalletUseCase> {

    private final WalletReadPort walletReadPort;

    // readOnly → replica (ADR-0004).
    @Override
    @Transactional(readOnly = true)
    public Wallet handle(final GetWalletUseCase useCase) {
        return walletReadPort.findById(useCase.customerId())
                .orElseThrow(() -> new WalletNotFoundException(useCase.customerId()));
    }
}
