-- Siparişin zaman çizelgesi, inbox tarafı: servisin bu sipariş için işlediği mesajlar (processed_at işlemin
-- transaction'ında, işin başında yazılır). Satır: epoch ms | yerel saat | tür | event | consumer.
SELECT (extract(epoch FROM processed_at) * 1000)::bigint,
       to_char(processed_at, 'HH24:MI:SS.MS'),
       :'service',
       'inbox',
       event_type,
       consumer
FROM inbox_event
WHERE aggregate_id = :'order_id';
