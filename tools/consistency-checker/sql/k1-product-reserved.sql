-- K1 (product_service): ürünün reserved'ı = RESERVED rezervasyon satırlarının toplamı.
-- 0 <= reserved <= on_hand zaten CHECK'te (products_stock_ck); burada asılı kalan ya da kaybolan rezervasyon aranır.
-- Satır başına: ürün id'si, ürünün reserved'ı, rezervasyonlardan hesaplanan.
SELECT p.id, p.reserved, coalesce(r.total, 0)
FROM products p
LEFT JOIN (SELECT l.product_id, sum(l.quantity) AS total
           FROM stock_reservation_lines l
           JOIN stock_reservations s ON s.id = l.reservation_id
           WHERE s.status = 'RESERVED'
           GROUP BY l.product_id) r ON r.product_id = p.id
WHERE p.reserved <> coalesce(r.total, 0)
ORDER BY p.id;
