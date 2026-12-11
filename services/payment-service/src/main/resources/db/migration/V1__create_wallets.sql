-- Müşterinin cüzdanı; id = customerId (05 §7). CHECK domain'in değişmezinin (0 ≤ held ≤ balance) ikinci güvenlik ağı:
-- bir hata domain'i atlarsa satır yazılmaz; Kafka tarafında DataIntegrityViolationException → retry → DLT.
CREATE TABLE wallets
(
    id         uuid          PRIMARY KEY,
    balance    numeric(19,4) NOT NULL,
    held       numeric(19,4) NOT NULL,
    currency   varchar(3)    NOT NULL,
    version    bigint        NOT NULL,
    created_at timestamptz   NOT NULL,
    updated_at timestamptz   NOT NULL,

    CONSTRAINT wallets_held_ck CHECK (held >= 0 AND held <= balance)
);
