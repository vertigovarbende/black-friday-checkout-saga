-- Yük verisi (order_service): yük ürünlerinin kopyası, product.sql ile aynı id, ad ve fiyat. product_version 1 =
-- ürünün catalog_version'ı: kopya product.changed'i beklemeden siparişe hazır. Kopyayı sonra product.changed
-- güncelleyebildiği için DO NOTHING.
INSERT INTO product_snapshots (id, name, unit_price, currency, product_version, version, created_at, updated_at)
SELECT ('0198a1b2-0000-7000-8000-' || lpad((2000 + n)::text, 12, '0'))::uuid,
       'Load Product ' || n,
       (49.90 + n * 10)::numeric(19,4),
       'TRY', 1, 0, now(), now()
FROM generate_series(1, 10) AS n
ON CONFLICT (id) DO NOTHING;

INSERT INTO product_snapshots (id, name, unit_price, currency, product_version, version, created_at, updated_at)
VALUES ('0198a1b2-0000-7000-8000-000000003001', 'Flash Product 1', 99.9000, 'TRY', 1, 0, now(), now())
ON CONFLICT (id) DO NOTHING;
