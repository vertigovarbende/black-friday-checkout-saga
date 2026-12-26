-- Durulma beklemesi (orchestrator_service): yolda, yani deadline'ı olan bitmemiş saga sayısı.
-- Takılmış saga'nın (deadline NULL) ilerlemesi beklenmez; onu K3 raporlar.
SELECT count(*)
FROM checkout_sagas
WHERE status IN ('RUNNING', 'COMPENSATING')
  AND step_deadline IS NOT NULL;
