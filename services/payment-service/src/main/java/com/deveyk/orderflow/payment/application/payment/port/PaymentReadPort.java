package com.deveyk.orderflow.payment.application.payment.port;

import com.deveyk.orderflow.payment.domain.payment.model.OrderId;
import com.deveyk.orderflow.payment.domain.payment.model.Payment;

import java.util.Optional;

public interface PaymentReadPort {

    Optional<Payment> findById(OrderId orderId);
}
