-- K2 (payment_service): cüzdanın held'i = müşterinin AUTHORIZED ödemelerinin toplamı.
-- 0 <= held <= balance zaten CHECK'te (wallets_held_ck); burada bırakılmayan ya da fazla bırakılan bloke aranır.
-- Satır başına: cüzdan (= müşteri) id'si, cüzdanın held'i, ödemelerden hesaplanan.
SELECT w.id, w.held, coalesce(a.total, 0)
FROM wallets w
LEFT JOIN (SELECT customer_id, sum(amount) AS total
           FROM payments
           WHERE status = 'AUTHORIZED'
           GROUP BY customer_id) a ON a.customer_id = w.id
WHERE w.held <> coalesce(a.total, 0)
ORDER BY w.id;
