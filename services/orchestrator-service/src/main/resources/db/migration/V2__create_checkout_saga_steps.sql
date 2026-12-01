-- Saga'nın adım geçmişi (08 §11): sadece ekleme, güncelleme ve silme yok. seq geçmişteki sıradır (1'den başlar).
-- message_id kaydı tetikleyen mesajın eventId'si; komutun gönderilmesinde ve timeout'ta yok. failure_code sadece
-- FAILED'da: ret sebebi ya da SAGA_TIMEOUT.
CREATE TABLE checkout_saga_steps
(
    saga_id      uuid        NOT NULL REFERENCES checkout_sagas (id),
    seq          integer     NOT NULL,
    step         varchar(30) NOT NULL,
    status       varchar(20) NOT NULL,
    message_id   uuid,
    failure_code varchar(50),
    occurred_at  timestamptz NOT NULL,

    CONSTRAINT checkout_saga_steps_pk PRIMARY KEY (saga_id, seq),
    CONSTRAINT checkout_saga_steps_seq_ck CHECK (seq > 0),
    CONSTRAINT checkout_saga_steps_step_ck CHECK (step IN ('ORDER_CREATED', 'STOCK_RESERVE', 'PAYMENT_AUTHORIZE',
        'PAYMENT_CAPTURE', 'ORDER_COMPLETE', 'ORDER_CANCEL', 'STOCK_RELEASE', 'PAYMENT_VOID')),
    CONSTRAINT checkout_saga_steps_status_ck CHECK (status IN ('STARTED', 'SUCCEEDED', 'FAILED')),
    CONSTRAINT checkout_saga_steps_failure_ck CHECK ((status = 'FAILED') = (failure_code IS NOT NULL))
);
