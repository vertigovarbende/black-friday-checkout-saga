package com.deveyk.orderflow.orchestrator.adapter.in.web.facade;

import com.deveyk.orderflow.orchestrator.adapter.in.web.response.CheckoutSagaResponse;

import java.util.UUID;

public interface CheckoutSagaFacade {

    CheckoutSagaResponse getCheckoutSaga(UUID orderId);
}
