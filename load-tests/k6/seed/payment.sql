-- Yük verisi (payment_service): 5 000 müşterinin cüzdanı; id formülü lib/load-data.js'deki customerId ile aynı.
-- 1..4500 zengin (siparişleri tamamlanır), 4501..5000 50 TRY (en ucuz yük ürünü 59.90 TRY: PAYMENT_DECLINED).
-- Bakiye ve bloke sonra değiştiği için DO NOTHING: tekrar çalıştırmak koşuların verisine dokunmaz.
INSERT INTO wallets (id, balance, held, currency, version, created_at, updated_at)
SELECT ('0198a1b2-1000-7000-8000-' || lpad(n::text, 12, '0'))::uuid,
       CASE WHEN n <= 4500 THEN 10000000.00 ELSE 50.00 END,
       0, 'TRY', 0, now(), now()
FROM generate_series(1, 5000) AS n
ON CONFLICT (id) DO NOTHING;
