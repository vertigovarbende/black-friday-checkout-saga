package com.deveyk.orderflow.payment.testsupport.builder;

import com.deveyk.orderflow.payment.application.payment.usecase.AuthorizePaymentUseCase;
import com.deveyk.orderflow.payment.domain.common.model.CustomerId;
import com.deveyk.orderflow.payment.domain.common.model.Money;
import com.deveyk.orderflow.payment.domain.payment.model.OrderId;
import com.deveyk.orderflow.payment.testsupport.PaymentValidTestData;
import com.deveyk.orderflow.shared.testsupport.TestDataBuilder;

public class AuthorizePaymentUseCaseBuilder implements TestDataBuilder<AuthorizePaymentUseCase> {

    private OrderId orderId;
    private CustomerId customerId;
    private Money amount;

    public AuthorizePaymentUseCaseBuilder withValidValues() {
        this.orderId = PaymentValidTestData.Order.ORDER_ID;
        this.customerId = PaymentValidTestData.Customer.CUSTOMER_ID;
        this.amount = PaymentValidTestData.Order.AMOUNT_MONEY;
        return this;
    }

    public AuthorizePaymentUseCaseBuilder withOrderId(final OrderId orderId) {
        this.orderId = orderId;
        return this;
    }

    public AuthorizePaymentUseCaseBuilder withCustomerId(final CustomerId customerId) {
        this.customerId = customerId;
        return this;
    }

    public AuthorizePaymentUseCaseBuilder withAmount(final Money amount) {
        this.amount = amount;
        return this;
    }

    @Override
    public AuthorizePaymentUseCase build() {
        return new AuthorizePaymentUseCase(orderId, customerId, amount);
    }
}
