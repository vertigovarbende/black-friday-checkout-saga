-- Sipariş başına ödeme; id = orderId (event-catalog.md §1). Müşterisi, tutarı ve para birimi olmayan VOIDED kayıt
-- kapanış kaydıdır (checkout-saga.md §6). Cüzdana FK yok: WALLET_NOT_FOUND ile reddedilen ödeme olmayan bir cüzdanı
-- gösterir. requested_at domain'in createdAt'idir (iş zamanı); created_at BaseEntity'nin teknik zamanı.
CREATE TABLE payments
(
    id               uuid          PRIMARY KEY,
    customer_id      uuid,
    amount           numeric(19,4),
    currency         varchar(3),
    status           varchar(20)   NOT NULL,
    decline_reason   varchar(30),
    requested_at     timestamptz   NOT NULL,
    last_modified_at timestamptz   NOT NULL,
    version          bigint        NOT NULL,
    created_at       timestamptz   NOT NULL,
    updated_at       timestamptz   NOT NULL,

    CONSTRAINT payments_status_ck CHECK (status IN ('AUTHORIZED', 'CAPTURED', 'VOIDED', 'DECLINED')),
    CONSTRAINT payments_decline_reason_ck CHECK (decline_reason IN ('WALLET_NOT_FOUND', 'INSUFFICIENT_FUNDS')),
    CONSTRAINT payments_decline_ck CHECK ((status = 'DECLINED') = (decline_reason IS NOT NULL)),
    CONSTRAINT payments_closing_record_ck CHECK ((customer_id IS NULL) = (amount IS NULL) AND (amount IS NULL) = (currency IS NULL)),
    CONSTRAINT payments_closing_status_ck CHECK (customer_id IS NOT NULL OR status = 'VOIDED'),
    CONSTRAINT payments_amount_ck CHECK (amount IS NULL OR amount > 0)
);

CREATE INDEX payments_customer_id_ix ON payments (customer_id);
