-- Koşunun saga'ları (orchestrator_service): HTTP 202 asenkron yolun gecikmesini gizler, uçtan uca süre burada.
-- Süre = saga'nın son değişikliği - başlangıcı (bitmiş saga'da bitiş anı). :'since' koşunun başlangıcı.
SELECT status,
       count(*)                                                                         AS sagas,
       round(percentile_cont(0.50) WITHIN GROUP (ORDER BY extract(epoch FROM last_modified_at - started_at))::numeric, 2) AS p50_s,
       round(percentile_cont(0.95) WITHIN GROUP (ORDER BY extract(epoch FROM last_modified_at - started_at))::numeric, 2) AS p95_s,
       round(percentile_cont(0.99) WITHIN GROUP (ORDER BY extract(epoch FROM last_modified_at - started_at))::numeric, 2) AS p99_s,
       round(max(extract(epoch FROM last_modified_at - started_at))::numeric, 2)        AS max_s
FROM checkout_sagas
WHERE started_at >= :'since'::timestamptz
GROUP BY status
ORDER BY status;
