package com.deveyk.orderflow.order.application.ratelimit.port;

import com.deveyk.orderflow.order.domain.order.model.CustomerId;

// Müşterinin bir isteği için jeton ister (09 §5). Her çağrı bir jeton harcar ya da reddedilir.
public interface RateLimitPort {

    RateLimitDecision tryAcquire(CustomerId customerId);
}
