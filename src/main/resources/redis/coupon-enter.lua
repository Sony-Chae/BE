-- 자리 잡기. KEYS[1] = coupon:gate:{couponId}, ARGV = userId, now(epoch ms). 반환값은 CouponGateResult 이름
local c = redis.call('HMGET', KEYS[1], 'total', 'issued', 'opensAt', 'closesAt', 'u:' .. ARGV[1])
if not c[1] then return 'NOT_LOADED' end

local now = tonumber(ARGV[2])
local closesAt = tonumber(c[4]) or 0
if now < tonumber(c[3]) then return 'NOT_OPEN' end
if closesAt > 0 and now >= closesAt then return 'CLOSED' end
if c[5] then return 'ALREADY_ISSUED' end
if tonumber(c[2]) >= tonumber(c[1]) then return 'SOLD_OUT' end

redis.call('HINCRBY', KEYS[1], 'issued', 1)
redis.call('HSET', KEYS[1], 'u:' .. ARGV[1], 1)
return 'ENTERED'
