-- Dakika başına saga süresi (orchestrator_service): sabit kalıyorsa yol yavaş ama yetişiyor; dakikalar ilerledikçe
-- büyüyorsa iş birikiyor (consumer'lar gelen hıza yetişemiyor, kuyruk uzuyor).
SELECT to_char(date_trunc('minute', started_at), 'HH24:MI')                                        AS minute,
       count(*)                                                                                    AS sagas,
       round(percentile_cont(0.50) WITHIN GROUP (ORDER BY extract(epoch FROM last_modified_at - started_at))::numeric, 2) AS p50_s,
       round(percentile_cont(0.95) WITHIN GROUP (ORDER BY extract(epoch FROM last_modified_at - started_at))::numeric, 2) AS p95_s
FROM checkout_sagas
WHERE started_at >= :'since'::timestamptz
  AND status IN ('COMPLETED', 'CANCELLED')
GROUP BY 1
ORDER BY 1;
