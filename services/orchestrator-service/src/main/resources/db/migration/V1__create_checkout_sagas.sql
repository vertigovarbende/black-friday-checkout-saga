-- Sipariş başına saga; id = orderId (event-catalog.md §1). CHECK'ler CheckoutSaga'nın kurallarının aynısı: son
-- durumda adım ve süre yok; telafide ve iptalde sebep var. Adım adları kalıcıdır, değiştirilmez (checkout-saga.md §9).
-- started_at domain'in başlangıç zamanı (iş zamanı); created_at BaseEntity'nin teknik zamanı. correlation_id
-- order.created'ın korelasyonu: zamanlayıcının gönderdiği komut aynı korelasyonla gider (5c).
CREATE TABLE checkout_sagas
(
    id                  uuid          PRIMARY KEY,
    customer_id         uuid          NOT NULL,
    total_amount        numeric(19,4) NOT NULL,
    currency            varchar(3)    NOT NULL,
    status              varchar(20)   NOT NULL,
    current_step        varchar(30),
    cancellation_reason varchar(30),
    step_deadline       timestamptz,
    step_attempts       integer       NOT NULL,
    correlation_id      varchar(128),
    started_at          timestamptz   NOT NULL,
    last_modified_at    timestamptz   NOT NULL,
    version             bigint        NOT NULL,
    created_at          timestamptz   NOT NULL,
    updated_at          timestamptz   NOT NULL,

    CONSTRAINT checkout_sagas_status_ck CHECK (status IN ('RUNNING', 'COMPENSATING', 'COMPLETED', 'CANCELLED')),
    CONSTRAINT checkout_sagas_forward_step_ck CHECK (status <> 'RUNNING'
        OR current_step IN ('STOCK_RESERVE', 'PAYMENT_AUTHORIZE', 'PAYMENT_CAPTURE', 'ORDER_COMPLETE')),
    CONSTRAINT checkout_sagas_compensation_step_ck CHECK (status <> 'COMPENSATING'
        OR current_step IN ('ORDER_CANCEL', 'STOCK_RELEASE', 'PAYMENT_VOID')),
    CONSTRAINT checkout_sagas_final_step_ck CHECK ((status IN ('COMPLETED', 'CANCELLED')) = (current_step IS NULL)),
    CONSTRAINT checkout_sagas_final_deadline_ck CHECK (status NOT IN ('COMPLETED', 'CANCELLED') OR step_deadline IS NULL),
    CONSTRAINT checkout_sagas_cancellation_reason_ck CHECK (cancellation_reason IN
        ('INSUFFICIENT_STOCK', 'PRICE_CHANGED', 'UNKNOWN_PRODUCT', 'PAYMENT_DECLINED', 'SAGA_TIMEOUT', 'CUSTOMER_REQUESTED')),
    CONSTRAINT checkout_sagas_cancellation_ck CHECK ((status IN ('COMPENSATING', 'CANCELLED')) = (cancellation_reason IS NOT NULL)),
    CONSTRAINT checkout_sagas_step_attempts_ck CHECK (step_attempts >= 0),
    CONSTRAINT checkout_sagas_total_amount_ck CHECK (total_amount > 0)
);

-- Zamanlayıcının sorgusu (5c): süresi dolmuş saga'lar. Son durumdaki ve takılmış saga'ların süresi yok, indekse girmez.
CREATE INDEX checkout_sagas_step_deadline_ix ON checkout_sagas (step_deadline) WHERE step_deadline IS NOT NULL;
