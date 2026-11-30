package com.deveyk.orderflow.payment.application.payment.port;

import com.deveyk.orderflow.payment.domain.payment.model.DeclineReason;
import com.deveyk.orderflow.payment.domain.payment.model.OrderId;
import com.deveyk.orderflow.payment.domain.payment.model.Payment;

// Saga'ya cevaplar (event-catalog.md §2.3).
public interface PaymentSagaEventPort {

    void publishPaymentAuthorized(Payment payment);

    void publishPaymentAuthorizeFailed(OrderId orderId, DeclineReason reason);

    void publishPaymentCaptured(Payment payment);

    void publishPaymentVoided(Payment payment);
}
