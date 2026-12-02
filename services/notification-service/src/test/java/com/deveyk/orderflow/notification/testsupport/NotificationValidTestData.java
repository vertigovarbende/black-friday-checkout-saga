package com.deveyk.orderflow.notification.testsupport;

import com.deveyk.orderflow.notification.domain.notification.model.CustomerId;
import com.deveyk.orderflow.notification.domain.notification.model.OrderId;

import java.time.Instant;
import java.util.UUID;

public final class NotificationValidTestData {

    public static final Instant NOW = Instant.parse("2026-11-27T10:10:00Z");
    public static final Instant LATER = Instant.parse("2026-11-27T10:15:00Z");

    private NotificationValidTestData() {
    }

    // order-service'in OrderValidTestData.Customer'ı ile aynı müşteri.
    public static final class Customer {

        public static final UUID ID = UUID.fromString("0198a1b2-0000-7000-8000-000000000001");
        public static final CustomerId CUSTOMER_ID = new CustomerId(ID);

        private Customer() {
        }
    }

    public static final class OtherCustomer {

        public static final UUID ID = UUID.fromString("0198a1b2-0000-7000-8000-000000000002");
        public static final CustomerId CUSTOMER_ID = new CustomerId(ID);

        private OtherCustomer() {
        }
    }

    // Sözleşmelerdeki (contracts/order.*.v1.json) sipariş.
    public static final class Order {

        public static final UUID ID = UUID.fromString("0198a1b2-0000-7000-8000-00000000a001");
        public static final OrderId ORDER_ID = new OrderId(ID);

        private Order() {
        }
    }
}
