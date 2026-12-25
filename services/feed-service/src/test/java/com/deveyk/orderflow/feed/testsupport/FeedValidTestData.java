package com.deveyk.orderflow.feed.testsupport;

import com.deveyk.orderflow.feed.domain.feed.model.FeedAmount;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Currency;
import java.util.UUID;

public final class FeedValidTestData {

    public static final Instant NOW = Instant.parse("2026-11-27T10:00:00Z");
    public static final FeedAmount AMOUNT = new FeedAmount(new BigDecimal("514.80"), Currency.getInstance("TRY"));
    public static final String CANCELLATION_REASON = "INSUFFICIENT_STOCK";

    private FeedValidTestData() {
    }

    // Sözleşmelerdeki (contracts/*.v1.json) sipariş.
    public static final class Order {

        public static final UUID ID = UUID.fromString("0198a1b2-0000-7000-8000-00000000a001");

        private Order() {
        }
    }
}
