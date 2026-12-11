package com.deveyk.orderflow.orchestrator.application.checkout.handler;

import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaReadPort;
import com.deveyk.orderflow.orchestrator.application.checkout.usecase.GetCheckoutSagaUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.exception.CheckoutSagaNotFoundException;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class GetCheckoutSagaUseCaseHandler implements UseCaseHandler<CheckoutSaga, GetCheckoutSagaUseCase> {

    private final CheckoutSagaReadPort checkoutSagaReadPort;

    // readOnly → replica (ADR-0004): okuyan bir an geriden gelebilir, E2E'ler bekleyerek okur.
    @Override
    @Transactional(readOnly = true)
    public CheckoutSaga handle(final GetCheckoutSagaUseCase useCase) {
        return checkoutSagaReadPort.findById(useCase.orderId())
                .orElseThrow(() -> new CheckoutSagaNotFoundException(useCase.orderId()));
    }
}
