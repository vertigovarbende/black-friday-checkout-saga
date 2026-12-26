-- Koşunun iptal sebepleri (orchestrator_service): yük verisinde beklenen PAYMENT_DECLINED (~%10, az bakiyeli
-- müşteriler); başka sebep (SAGA_TIMEOUT, PRICE_CHANGED, INSUFFICIENT_STOCK) yük altında bir şeyin ters gittiğini söyler.
SELECT cancellation_reason, count(*) AS sagas
FROM checkout_sagas
WHERE started_at >= :'since'::timestamptz
  AND status = 'CANCELLED'
GROUP BY cancellation_reason
ORDER BY sagas DESC;
