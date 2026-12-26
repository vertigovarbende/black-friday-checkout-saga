-- K3 (orchestrator_service): takılmış ya da süresi payından fazla geçmiş, bitmemiş saga yok.
-- Deneme sınırına varan saga'nın step_deadline'ı NULL'a çekilir (CheckoutSaga.onTimeout → STUCK), o da sayılır.
-- Satır başına: saga (= sipariş) id'si, durum, adım, deadline (boşsa takılmış).
SELECT id, status, current_step, coalesce(step_deadline::text, 'stuck')
FROM checkout_sagas
WHERE status IN ('RUNNING', 'COMPENSATING')
  AND (step_deadline IS NULL OR step_deadline < now() - interval :'deadline_grace')
ORDER BY started_at;
