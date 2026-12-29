-- Satış başladığından beri flash ürününü içeren siparişler, duruma göre. Küme kapının kurulumundakiyle aynı
-- (OrderRepository.sumQuantityOrderedSince: placed_at >= startsAt, bütün durumlar; 09 §6).
\echo 'orders with the flash product since the sale started (order_service)'
SELECT o.status,
       coalesce(o.cancellation_reason, '-') AS reason,
       count(*)                             AS orders,
       sum(l.quantity)                      AS quantity
FROM orders o
JOIN order_lines l ON l.order_id = o.id
WHERE l.product_id = :'product_id'
  AND o.placed_at >= to_timestamp(:starts_ms / 1000.0)
GROUP BY o.status, o.cancellation_reason
ORDER BY o.status, reason;
