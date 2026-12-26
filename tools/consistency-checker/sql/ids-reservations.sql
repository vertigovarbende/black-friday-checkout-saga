-- S1, S2 (product_service): kesinleşmiş ve hâlâ ayrılmış duran rezervasyonların id'leri (= orderId), durumuyla.
-- RELEASED / REJECTED ve satırsız RELEASED kapanış kayıtları iptal edilen siparişte beklenen sonuç, listelenmez.
SELECT status, id
FROM stock_reservations
WHERE status IN ('COMMITTED', 'RESERVED');
