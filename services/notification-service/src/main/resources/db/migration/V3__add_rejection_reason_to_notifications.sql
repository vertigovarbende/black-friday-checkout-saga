-- Müşterinin iptal isteği reddedildi bildirimi (checkout.cancel.rejected, checkout-saga.md §4, Faz 3 adım 9).
-- rejection_reason sadece CANCEL_REJECTED'da dolu; sipariş ve tip başına bir bildirim kuralı (unique) aynen geçerli.
ALTER TABLE notifications
    ADD COLUMN rejection_reason varchar(30);

ALTER TABLE notifications
    DROP CONSTRAINT notifications_type_ck;

ALTER TABLE notifications
    ADD CONSTRAINT notifications_type_ck CHECK (type IN ('ORDER_COMPLETED', 'ORDER_CANCELLED', 'CANCEL_REJECTED'));

ALTER TABLE notifications
    ADD CONSTRAINT notifications_rejection_reason_ck CHECK (rejection_reason IN ('ALREADY_CAPTURED', 'ALREADY_COMPLETED'));

ALTER TABLE notifications
    ADD CONSTRAINT notifications_rejection_ck CHECK ((type = 'CANCEL_REJECTED') = (rejection_reason IS NOT NULL));
