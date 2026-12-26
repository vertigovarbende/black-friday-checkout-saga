package com.deveyk.orderflow.e2e.support;

public final class E2eContract {

    private E2eContract() {
    }

    // order-service: siparişin durumu. Saga bitene kadar PENDING.
    public static final class OrderStatus {

        public static final String PENDING = "PENDING";
        public static final String COMPLETED = "COMPLETED";
        public static final String CANCELLED = "CANCELLED";

        private OrderStatus() {
        }
    }

    // Siparişin ve iptal bildiriminin cancellationReason'ı.
    public static final class CancellationReason {

        public static final String INSUFFICIENT_STOCK = "INSUFFICIENT_STOCK";
        public static final String PAYMENT_DECLINED = "PAYMENT_DECLINED";
        public static final String SAGA_TIMEOUT = "SAGA_TIMEOUT";
        public static final String CUSTOMER_REQUESTED = "CUSTOMER_REQUESTED";

        private CancellationReason() {
        }
    }

    // orchestrator-service: saga'nın adımları (currentStep, history).
    public static final class SagaStep {

        public static final String PAYMENT_AUTHORIZE = "PAYMENT_AUTHORIZE";
        public static final String PAYMENT_CAPTURE = "PAYMENT_CAPTURE";
        public static final String CANCEL_REQUEST = "CANCEL_REQUEST";

        private SagaStep() {
        }
    }

    // İptal isteğinin ret sebebi: saga adımının failureCode'u ve ret bildiriminin rejectionReason'ı.
    public static final class CancelRejectionReason {

        public static final String ALREADY_CAPTURED = "ALREADY_CAPTURED";

        private CancelRejectionReason() {
        }
    }

    // notification-service: bildirimin tipi.
    public static final class NotificationType {

        public static final String ORDER_COMPLETED = "ORDER_COMPLETED";
        public static final String ORDER_CANCELLED = "ORDER_CANCELLED";
        public static final String CANCEL_REJECTED = "CANCEL_REJECTED";

        private NotificationType() {
        }
    }

    // feed-service: panelin olay tipi.
    public static final class FeedEventType {

        public static final String ORDER_CREATED = "ORDER_CREATED";
        public static final String PAYMENT_CAPTURED = "PAYMENT_CAPTURED";
        public static final String ORDER_COMPLETED = "ORDER_COMPLETED";
        public static final String ORDER_CANCELLED = "ORDER_CANCELLED";

        private FeedEventType() {
        }
    }

    // feed-service'in Pub/Sub kanalı (orderflow.feed.live.channel): her replika abone.
    public static final class FeedChannel {

        public static final String LIVE = "orderflow:feed:live";

        private FeedChannel() {
        }
    }

    // Hata gövdesinin kodu (06).
    public static final class ErrorCode {

        public static final String TOO_MANY_REQUESTS = "GEN_012";
        public static final String PRODUCT_NOT_AVAILABLE = "ORD_023";
        public static final String FLASH_SALE_SOLD_OUT = "ORD_024";
        public static final String REDIS_UNAVAILABLE = "RDS_001";

        private ErrorCode() {
        }
    }
}
