-- Yük verisi (product_service): yük ürünleri 2001..2010, stok 1 000 000. id'ler ve fiyatlar order.sql ile birebir
-- aynı olmalı (farklı fiyat her siparişi PRICE_CHANGED ile reddettirir). catalog_version 1 = kopyanın product_version'ı.
-- Stok ve rezervasyon sonra değiştiği için DO NOTHING.
INSERT INTO products (id, name, unit_price, currency, on_hand, reserved, catalog_version, version, created_at, updated_at)
SELECT ('0198a1b2-0000-7000-8000-' || lpad((2000 + n)::text, 12, '0'))::uuid,
       'Load Product ' || n,
       (49.90 + n * 10)::numeric(19,4),
       'TRY', 1000000, 0, 1, 0, now(), now()
FROM generate_series(1, 10) AS n
ON CONFLICT (id) DO NOTHING;

INSERT INTO products (id, name, unit_price, currency, on_hand, reserved, catalog_version, version, created_at, updated_at)
VALUES ('0198a1b2-0000-7000-8000-000000003001', 'Flash Product 1', 99.9000, 'TRY', 1000000, 0, 1, 0, now(), now())
ON CONFLICT (id) DO NOTHING;
