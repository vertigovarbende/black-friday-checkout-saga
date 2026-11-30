package com.deveyk.orderflow.orchestrator.application.checkout.port;

import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;

import java.util.Optional;

public interface CheckoutSagaReadPort {

    Optional<CheckoutSaga> findById(OrderId orderId);
}
