-- S1, S2 (order_service): son durumdaki siparişlerin id'leri, durumuyla.
SELECT status, id
FROM orders
WHERE status IN ('COMPLETED', 'CANCELLED');
