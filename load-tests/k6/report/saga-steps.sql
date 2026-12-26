-- Adım başına süre (orchestrator_service): komutun gönderilmesinden (STARTED) cevabın gelmesine (SUCCEEDED / FAILED)
-- kadar. Her adım iki outbox → Debezium → Kafka yolculuğu ve katılımcının işi; saga'nın zamanının nerede geçtiğini söyler.
-- Timeout'ta yeniden gönderilen komut yeni bir STARTED'tır, cevabı gelene kadar ayrı sayılır.
WITH runs AS (
    SELECT st.step,
           st.status,
           st.occurred_at,
           lead(st.step) OVER w        AS next_step,
           lead(st.status) OVER w      AS next_status,
           lead(st.occurred_at) OVER w AS next_at
    FROM checkout_saga_steps st
    JOIN checkout_sagas s ON s.id = st.saga_id
    WHERE s.started_at >= :'since'::timestamptz
    WINDOW w AS (PARTITION BY st.saga_id ORDER BY st.seq)
)
SELECT step,
       count(*)                                                                                       AS runs,
       round(percentile_cont(0.50) WITHIN GROUP (ORDER BY extract(epoch FROM next_at - occurred_at))::numeric, 2) AS p50_s,
       round(percentile_cont(0.95) WITHIN GROUP (ORDER BY extract(epoch FROM next_at - occurred_at))::numeric, 2) AS p95_s,
       round(max(extract(epoch FROM next_at - occurred_at))::numeric, 2)                           AS max_s
FROM runs
WHERE status = 'STARTED'
  AND next_step = step
  AND next_status IN ('SUCCEEDED', 'FAILED')
GROUP BY step
ORDER BY min(occurred_at);
