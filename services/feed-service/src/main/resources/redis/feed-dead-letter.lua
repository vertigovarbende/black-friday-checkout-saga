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
-- Önce XACK: 0 dönerse kayıt zaten onaylanmış, dead stream'e yazılmaz. Lettuce cevabı gelmemiş komutu yeniden
-- gönderdiğinde (deney 7.6) script ikinci kez çalışsa da dead stream'de tek kayıt olur.
--
-- Döner: dead kaydın id'si; kayıt zaten onaylanmışsa nil.

if redis.call('XACK', KEYS[1], ARGV[1], ARGV[2]) == 0 then
    return false
end

return redis.call('XADD', KEYS[2], 'MAXLEN', '~', ARGV[3], '*', unpack(ARGV, 4))
