-- Siparişin zaman çizelgesi, outbox tarafı: servisin bu sipariş için yazdığı event'ler (aggregate_id = orderId).
-- Satır: epoch ms | yerel saat | tür | event | topic. :'service' satıra servisin adını yazar.
SELECT (extract(epoch FROM created_at) * 1000)::bigint,
       to_char(created_at, 'HH24:MI:SS.MS'),
       :'service',
       'outbox',
       event_type,
       topic
FROM outbox_event
WHERE aggregate_id = :'order_id';
