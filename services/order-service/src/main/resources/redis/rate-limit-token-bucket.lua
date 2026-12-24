-- Müşteri başına token bucket (09 §5, deney 9). RedisRateLimitAdapter çağırır.
--
-- KEYS[1]  kova: orderflow:order:rate-limit:<customerId> (hash: tokens, ts)
-- ARGV[1]  kapasite
-- ARGV[2]  ms başına jeton
--
-- Saat Redis'in TIME'ı: instance'ların saat farkı kovayı bozmasın (deney 9.4). Geçen süre kadar jeton eklenir
-- (kapasiteyi aşmadan; eksi süre sıfıra kırpılır), 1 jeton harcanır. Key'in ömrü kovanın dolma süresi: o kadar boşta
-- kalan müşterinin kovası zaten dolu olurdu (deney 9.5).
--
-- Döner: {1, 0} izin, {0, beklenecek ms} ret.

local capacity = tonumber(ARGV[1])
local rate = tonumber(ARGV[2])
local time = redis.call('TIME')
local now = tonumber(time[1]) * 1000 + math.floor(tonumber(time[2]) / 1000)

local state = redis.call('HMGET', KEYS[1], 'tokens', 'ts')
local tokens = tonumber(state[1])
local ts = tonumber(state[2])
if tokens == nil then
    tokens = capacity
    ts = now
end

tokens = math.min(capacity, tokens + math.max(0, now - ts) * rate)

local allowed = 0
local retry = 0
if tokens >= 1 then
    tokens = tokens - 1
    allowed = 1
else
    retry = math.ceil((1 - tokens) / rate)
end

redis.call('HSET', KEYS[1], 'tokens', tokens, 'ts', now)
redis.call('PEXPIRE', KEYS[1], math.ceil(capacity / rate))
return {allowed, retry}
