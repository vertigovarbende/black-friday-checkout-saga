-- Flash sale stok kapısından geçiş (09 §6). RedisFlashSaleGateAdapter çağırır.
--
-- KEYS     kapılar: orderflow:order:stock-gate:<productId>:<startsAt epoch ms>, siparişin kapılı satırları sırasıyla
-- ARGV     aynı sırada istenen adetler
--
-- Önce bütün kapılara bakar, sonra hepsini düşer: hepsi ya da hiçbiri, kapı eksiye inmez (deney 7.3 – 7.4).
-- Döngü siparişin satır sayısıyla sınırlı. DECRBY key'in ömrünü (satışın sonu) korur.
--
-- Döner: {1} düşüldü, {2, i} i. kapı yetmedi, {3, i, j, …} bu kapılar kurulu değil. İndeksler 1'den başlar.

local missing = {}
for i = 1, #KEYS do
    local left = redis.call('GET', KEYS[i])
    if not left then
        missing[#missing + 1] = i
    elseif tonumber(left) < tonumber(ARGV[i]) then
        return {2, i}
    end
end

if #missing > 0 then
    table.insert(missing, 1, 3)
    return missing
end

for i = 1, #KEYS do
    redis.call('DECRBY', KEYS[i], ARGV[i])
end
return {1}
