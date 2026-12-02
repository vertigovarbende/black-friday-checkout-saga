-- Gönderilen bildirimlerin kaydı (05 §7); satırlar sadece eklenir. Sipariş ve tip başına bir bildirim: order-service
-- cevabı yeni eventId ile yeniden yayınlayabilir (checkout-saga.md §5), inbox onu yakalamaz; unique ikinci bildirimi
-- engeller. notified_at domain'in zamanı (iş zamanı); created_at BaseEntity'nin teknik zamanı.
CREATE TABLE notifications
(
    id                  uuid        PRIMARY KEY,
    order_id            uuid        NOT NULL,
    customer_id         uuid        NOT NULL,
    type                varchar(30) NOT NULL,
    cancellation_reason varchar(30),
    notified_at         timestamptz NOT NULL,
    version             bigint      NOT NULL,
    created_at          timestamptz NOT NULL,
    updated_at          timestamptz NOT NULL,

    CONSTRAINT notifications_type_ck CHECK (type IN ('ORDER_COMPLETED', 'ORDER_CANCELLED')),
    CONSTRAINT notifications_cancellation_reason_ck CHECK (cancellation_reason IN
        ('INSUFFICIENT_STOCK', 'PRICE_CHANGED', 'UNKNOWN_PRODUCT', 'PAYMENT_DECLINED', 'SAGA_TIMEOUT', 'CUSTOMER_REQUESTED')),
    CONSTRAINT notifications_cancellation_ck CHECK ((type = 'ORDER_CANCELLED') = (cancellation_reason IS NOT NULL)),
    CONSTRAINT notifications_order_type_uk UNIQUE (order_id, type)
);

-- GET /api/v1/notifications: müşterinin en yeni bildirimleri.
CREATE INDEX notifications_customer_notified_at_ix ON notifications (customer_id, notified_at DESC);
