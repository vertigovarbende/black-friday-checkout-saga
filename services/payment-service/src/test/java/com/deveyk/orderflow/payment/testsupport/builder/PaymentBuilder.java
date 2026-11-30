package com.deveyk.orderflow.payment.testsupport.builder;

import com.deveyk.orderflow.payment.domain.common.model.CustomerId;
import com.deveyk.orderflow.payment.domain.common.model.Money;
import com.deveyk.orderflow.payment.domain.payment.model.DeclineReason;
import com.deveyk.orderflow.payment.domain.payment.model.OrderId;
import com.deveyk.orderflow.payment.domain.payment.model.Payment;
import com.deveyk.orderflow.payment.domain.payment.model.PaymentStatus;
import com.deveyk.orderflow.payment.testsupport.PaymentValidTestData;
import com.deveyk.orderflow.shared.testsupport.TestDataBuilder;

import java.time.Instant;

public class PaymentBuilder implements TestDataBuilder<Payment> {

    private OrderId id;
    private CustomerId customerId;
    private Money amount;
    private PaymentStatus status;
    private DeclineReason declineReason;
    private Instant createdAt;
    private Instant lastModifiedAt;
    private long version;

    // AUTHORIZED: müşterinin siparişi için 514.80 TRY bloke
    public PaymentBuilder withValidValues() {
        this.id = PaymentValidTestData.Order.ORDER_ID;
        this.customerId = PaymentValidTestData.Customer.CUSTOMER_ID;
        this.amount = PaymentValidTestData.Order.AMOUNT_MONEY;
        this.status = PaymentStatus.AUTHORIZED;
        this.declineReason = null;
        this.createdAt = PaymentValidTestData.NOW;
        this.lastModifiedAt = PaymentValidTestData.NOW;
        this.version = 0L;
        return this;
    }

    public PaymentBuilder withDecline(final DeclineReason reason) {
        this.status = PaymentStatus.DECLINED;
        this.declineReason = reason;
        return this;
    }

    // Müşterisiz, tutarsız VOIDED kapanış kaydı
    public PaymentBuilder withClosingRecord() {
        this.status = PaymentStatus.VOIDED;
        this.customerId = null;
        this.amount = null;
        return this;
    }

    public PaymentBuilder withId(final OrderId id) {
        this.id = id;
        return this;
    }

    public PaymentBuilder withCustomerId(final CustomerId customerId) {
        this.customerId = customerId;
        return this;
    }

    public PaymentBuilder withAmount(final Money amount) {
        this.amount = amount;
        return this;
    }

    public PaymentBuilder withStatus(final PaymentStatus status) {
        this.status = status;
        return this;
    }

    public PaymentBuilder withDeclineReason(final DeclineReason declineReason) {
        this.declineReason = declineReason;
        return this;
    }

    public PaymentBuilder withCreatedAt(final Instant createdAt) {
        this.createdAt = createdAt;
        return this;
    }

    public PaymentBuilder withLastModifiedAt(final Instant lastModifiedAt) {
        this.lastModifiedAt = lastModifiedAt;
        return this;
    }

    public PaymentBuilder withVersion(final long version) {
        this.version = version;
        return this;
    }

    @Override
    public Payment build() {
        return Payment.rehydrate()
                .id(this.id)
                .customerId(this.customerId)
                .amount(this.amount)
                .status(this.status)
                .declineReason(this.declineReason)
                .createdAt(this.createdAt)
                .lastModifiedAt(this.lastModifiedAt)
                .version(this.version)
                .build();
    }
}
