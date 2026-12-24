-- Görev kilidini bırakmak (09 §7, deney 10.2). RedisJobLockAdapter çağırır.
--
-- KEYS[1]  kilit: orderflow:orchestrator:lock:<job>
-- ARGV[1]  bu alışın token'ı (her alışta yeni UUID)
--
-- Sadece token bizimse siler: kilidin süresi dolup başka bir replika aldıysa onun kilidine dokunmaz. GET ile DEL aynı
-- script'te: arada başka bir sahip giremez.
--
-- Döner: 1 silindi, 0 kilit artık bizim değil (ya da hiç yok).

if redis.call('GET', KEYS[1]) == ARGV[1] then
    return redis.call('DEL', KEYS[1])
end
return 0
