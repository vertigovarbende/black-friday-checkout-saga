package com.deveyk.orderflow.orchestrator.adapter.in.web.mapper;

import com.deveyk.orderflow.orchestrator.application.checkout.usecase.GetCheckoutSagaUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;

import java.util.UUID;

public final class CheckoutSagaRequestToUseCaseMapper {

    private CheckoutSagaRequestToUseCaseMapper() {
    }

    // Saga'nın kimliği siparişinkidir.
    public static GetCheckoutSagaUseCase toGetCheckoutSagaUseCase(final UUID orderId) {
        return new GetCheckoutSagaUseCase(new OrderId(orderId));
    }
}
