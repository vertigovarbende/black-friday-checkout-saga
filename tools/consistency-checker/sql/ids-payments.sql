-- S1, S2 (payment_service): tahsil edilmiş ve hâlâ bloke duran ödemelerin id'leri (= orderId), durumuyla.
-- VOIDED / DECLINED ve kapanış kayıtları (müşterisiz VOIDED) iptal edilen siparişte beklenen sonuç, listelenmez.
SELECT status, id
FROM payments
WHERE status IN ('CAPTURED', 'AUTHORIZED');
