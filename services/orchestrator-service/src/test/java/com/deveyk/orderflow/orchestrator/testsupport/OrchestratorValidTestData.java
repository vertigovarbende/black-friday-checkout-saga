package com.deveyk.orderflow.orchestrator.testsupport;

import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutLine;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaTimeoutPolicy;
import com.deveyk.orderflow.orchestrator.domain.common.model.CustomerId;
import com.deveyk.orderflow.orchestrator.domain.common.model.Money;
import com.deveyk.orderflow.orchestrator.domain.common.model.ProductId;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Currency;
import java.util.UUID;

public final class OrchestratorValidTestData {

    public static final Instant NOW = Instant.parse("2026-11-30T10:00:00Z");
    public static final Currency TRY = Currency.getInstance("TRY");

    // application.yml'deki varsayılanlar: komut başına 30 s, ileri adımlarda en fazla 5 gönderim.
    public static final Duration STEP_TIMEOUT = Duration.ofSeconds(30);
    public static final int MAX_STEP_ATTEMPTS = 5;
    public static final SagaTimeoutPolicy POLICY = new SagaTimeoutPolicy(STEP_TIMEOUT, MAX_STEP_ATTEMPTS);

    private OrchestratorValidTestData() {
    }

    // order-service ve payment-service'in testlerindeki müşteri.
    public static final class Customer {

        public static final UUID ID = UUID.fromString("0198a1b2-0000-7000-8000-000000000001");
        public static final CustomerId CUSTOMER_ID = new CustomerId(ID);

        private Customer() {
        }
    }

    // product-service'in seed'indeki ilk ürün.
    public static final class Product {

        public static final UUID ID = UUID.fromString("0198a1b2-0000-7000-8000-000000001001");
        public static final ProductId PRODUCT_ID = new ProductId(ID);
        public static final BigDecimal UNIT_PRICE = new BigDecimal("257.40");
        public static final Money UNIT_PRICE_MONEY = new Money(UNIT_PRICE, TRY);

        private Product() {
        }
    }

    // payment-service'in testlerindeki sipariş: 2 × 257.40 = 514.80 TRY.
    public static final class Order {

        public static final UUID ID = UUID.fromString("0198a1b2-0000-7000-8000-000000000201");
        public static final OrderId ORDER_ID = new OrderId(ID);
        public static final int QUANTITY = 2;
        public static final BigDecimal TOTAL_AMOUNT = new BigDecimal("514.80");
        public static final Money TOTAL_AMOUNT_MONEY = new Money(TOTAL_AMOUNT, TRY);
        public static final CheckoutLine LINE = new CheckoutLine(Product.PRODUCT_ID, QUANTITY, Product.UNIT_PRICE_MONEY);

        private Order() {
        }
    }

    public static Money tryAmount(final String amount) {
        return new Money(new BigDecimal(amount), TRY);
    }
}
