-- Okunamayan ya da teslim sınırını aşan kaydı dead stream'e taşımak (09 §8, deney 12.4). RedisFeedStreamConsumerAdapter
-- çağırır.
--
-- KEYS[1]  akış: orderflow:feed:events
-- KEYS[2]  dead stream: orderflow:feed:events:dead
-- ARGV[1]  consumer group
-- ARGV[2]  kaydın id'si
-- ARGV[3]  dead stream'in MAXLEN ~ sınırı
-- ARGV[4…] dead kaydın alanları: ad, değer, ad, değer …
--
-- XADD ile XACK aynı script'te: arada çökülürse kayıt ne kaybolur ne de dead stream'e iki kez yazılır.
--
-- Döner: dead kaydın id'si.

local deadId = redis.call('XADD', KEYS[2], 'MAXLEN', '~', ARGV[3], '*', unpack(ARGV, 4))
redis.call('XACK', KEYS[1], ARGV[1], ARGV[2])
return deadId
