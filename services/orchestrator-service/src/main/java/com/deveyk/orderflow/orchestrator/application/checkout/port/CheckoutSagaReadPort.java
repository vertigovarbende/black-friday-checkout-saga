package com.deveyk.orderflow.orchestrator.application.checkout.port;

import com.deveyk.orderflow.orchestrator.application.checkout.model.DueCheckoutSaga;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface CheckoutSagaReadPort {

    Optional<CheckoutSaga> findById(OrderId orderId);

    // Süresi now'da ya da önce dolmuş saga'lar, en eski süre önce; en fazla limit tane. Son durumdaki ve takılmış
    // saga'ların süresi yoktur, gelmezler.
    List<DueCheckoutSaga> findDue(Instant now, int limit);
}
