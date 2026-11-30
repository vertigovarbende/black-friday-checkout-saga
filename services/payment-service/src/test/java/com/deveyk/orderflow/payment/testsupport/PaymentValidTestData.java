package com.deveyk.orderflow.payment.testsupport;

import com.deveyk.orderflow.payment.domain.common.model.CustomerId;
import com.deveyk.orderflow.payment.domain.common.model.Money;
import com.deveyk.orderflow.payment.domain.payment.model.OrderId;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Currency;
import java.util.UUID;

public final class PaymentValidTestData {

    public static final Instant NOW = Instant.parse("2026-11-30T10:00:00Z");
    public static final Instant LATER = Instant.parse("2026-11-30T10:05:00Z");
    public static final Currency TRY = Currency.getInstance("TRY");

    private PaymentValidTestData() {
    }

    // order-service'in OrderValidTestData.Customer'ı ile aynı müşteri.
    public static final class Customer {

        public static final UUID ID = UUID.fromString("0198a1b2-0000-7000-8000-000000000001");
        public static final CustomerId CUSTOMER_ID = new CustomerId(ID);
        public static final BigDecimal BALANCE = new BigDecimal("1000.00");
        public static final Money BALANCE_MONEY = new Money(BALANCE, TRY);

        private Customer() {
        }
    }

    public static final class OtherCustomer {

        public static final UUID ID = UUID.fromString("0198a1b2-0000-7000-8000-000000000002");
        public static final CustomerId CUSTOMER_ID = new CustomerId(ID);

        private OtherCustomer() {
        }
    }

    // product-service'in testlerindeki siparişle aynı kimlik.
    public static final class Order {

        public static final UUID ID = UUID.fromString("0198a1b2-0000-7000-8000-000000000201");
        public static final OrderId ORDER_ID = new OrderId(ID);
        public static final BigDecimal AMOUNT = new BigDecimal("514.80");
        public static final Money AMOUNT_MONEY = new Money(AMOUNT, TRY);

        private Order() {
        }
    }

    public static Money tryAmount(final String amount) {
        return new Money(new BigDecimal(amount), TRY);
    }
}
