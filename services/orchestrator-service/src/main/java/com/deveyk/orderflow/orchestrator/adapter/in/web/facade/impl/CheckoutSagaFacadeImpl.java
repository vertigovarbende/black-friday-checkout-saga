package com.deveyk.orderflow.orchestrator.adapter.in.web.facade.impl;

import com.deveyk.orderflow.orchestrator.adapter.in.web.facade.CheckoutSagaFacade;
import com.deveyk.orderflow.orchestrator.adapter.in.web.mapper.CheckoutSagaRequestToUseCaseMapper;
import com.deveyk.orderflow.orchestrator.adapter.in.web.mapper.CheckoutSagaToResponseMapper;
import com.deveyk.orderflow.orchestrator.adapter.in.web.response.CheckoutSagaResponse;
import com.deveyk.orderflow.orchestrator.application.checkout.usecase.GetCheckoutSagaUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@RequiredArgsConstructor
class CheckoutSagaFacadeImpl implements CheckoutSagaFacade {

    private final UseCaseHandler<CheckoutSaga, GetCheckoutSagaUseCase> getCheckoutSagaUseCaseHandler;

    @Override
    public CheckoutSagaResponse getCheckoutSaga(final UUID orderId) {
        final CheckoutSaga saga = getCheckoutSagaUseCaseHandler.handle(CheckoutSagaRequestToUseCaseMapper.toGetCheckoutSagaUseCase(orderId));
        return CheckoutSagaToResponseMapper.toCheckoutSagaResponse(saga);
    }
}
