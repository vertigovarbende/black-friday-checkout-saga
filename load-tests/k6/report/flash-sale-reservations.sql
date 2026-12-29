-- Aynı siparişlerin stok tarafı: product-service'in rezervasyonları (kesin kontrol burada, 09 §6). id = orderId;
-- order_ids flash-sale.sh'in order_service'ten aldığı liste.
\echo 'reservations of those orders (product_service)'
SELECT r.status,
       coalesce(r.rejection_reason, '-') AS reason,
       count(*)                          AS reservations,
       sum(l.quantity)                   AS quantity
FROM stock_reservations r
JOIN stock_reservation_lines l ON l.reservation_id = r.id
WHERE l.product_id = :'product_id'
  AND r.id = ANY (string_to_array(:'order_ids', ',')::uuid[])
GROUP BY r.status, r.rejection_reason
ORDER BY r.status, reason;
