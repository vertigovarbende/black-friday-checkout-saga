-- S1, S2 (orchestrator_service): bitmiş saga'ların id'leri (= orderId), durumuyla.
SELECT status, id
FROM checkout_sagas
WHERE status IN ('COMPLETED', 'CANCELLED');
