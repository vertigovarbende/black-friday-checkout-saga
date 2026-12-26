-- K4 (order_service): belli bir süreden eski PENDING sipariş yok.
-- Saga'sı hiç başlamamış (order.created yolda kalmış) siparişler de burada görünür.
-- Satır başına: sipariş id'si, verildiği an.
SELECT id, placed_at
FROM orders
WHERE status = 'PENDING'
  AND placed_at < now() - interval :'pending_max_age'
ORDER BY placed_at;
