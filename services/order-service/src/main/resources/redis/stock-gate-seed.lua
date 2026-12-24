-- Flash sale stok kapısını kurmak (09 §6). RedisFlashSaleGateAdapter çağırır.
--
-- KEYS[1]  kapı: orderflow:order:stock-gate:<productId>:<startsAt epoch ms>
-- ARGV[1]  kalan adet (satışın miktarı eksi satış başladığından beri sipariş edilen)
-- ARGV[2]  satışın bitişi, epoch ms: kapının ömrü
--
-- Kapı varsa dokunmaz (NX): iki instance aynı anda kurarsa ilki kazanır.
--
-- Döner: 1 kuruldu, 0 zaten vardı.

if redis.call('SET', KEYS[1], ARGV[1], 'NX', 'PXAT', ARGV[2]) then
    return 1
end
return 0
