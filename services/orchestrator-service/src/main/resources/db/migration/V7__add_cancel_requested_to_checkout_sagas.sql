-- Müşterinin iptal isteği (checkout-saga.md §4, Faz 3 adım 9). Kabul edilmiş istek saga'yı ya geri alınabilir adımda
-- (T2 / T3) bekletir ya da telafiye götürür; tamamlanmış saga taşıyamaz (CheckoutSaga'nın kuralı). Kabul ve ret adım
-- geçmişine CANCEL_REQUEST kaydıyla yazılır.
ALTER TABLE checkout_sagas
    ADD COLUMN cancel_requested boolean NOT NULL DEFAULT false;

ALTER TABLE checkout_sagas
    ADD CONSTRAINT checkout_sagas_cancel_requested_ck CHECK (NOT cancel_requested
        OR status IN ('COMPENSATING', 'CANCELLED')
        OR (status = 'RUNNING' AND current_step IN ('STOCK_RESERVE', 'PAYMENT_AUTHORIZE')));

ALTER TABLE checkout_saga_steps
    DROP CONSTRAINT checkout_saga_steps_step_ck;

ALTER TABLE checkout_saga_steps
    ADD CONSTRAINT checkout_saga_steps_step_ck CHECK (step IN ('ORDER_CREATED', 'STOCK_RESERVE', 'PAYMENT_AUTHORIZE',
        'PAYMENT_CAPTURE', 'ORDER_COMPLETE', 'ORDER_CANCEL', 'STOCK_RELEASE', 'PAYMENT_VOID', 'CANCEL_REQUEST'));
