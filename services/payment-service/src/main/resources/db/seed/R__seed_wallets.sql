-- Lokal çalıştırma için cüzdanlar. …0001 order-service'in demo müşterisi (X-User-Id); …0002 az bakiyeli
-- (INSUFFICIENT_FUNDS); …0003'ün cüzdanı yok (WALLET_NOT_FOUND). Testler bu dosyayı değil, PaymentDatabaseCleaner'ın
-- eklediği cüzdanı kullanır. Satırlar sonra değişebildiği için (bloke, tahsilat) DO NOTHING.
INSERT INTO wallets (id, balance, held, currency, version, created_at, updated_at)
VALUES ('0198a1b2-0000-7000-8000-000000000001', 50000.00, 0, 'TRY', 0, now(), now()),
       ('0198a1b2-0000-7000-8000-000000000002',   100.00, 0, 'TRY', 0, now(), now())
ON CONFLICT (id) DO NOTHING;
