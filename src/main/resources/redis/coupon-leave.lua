-- 자리 돌려주기. KEYS[1] = coupon:gate:{couponId}, ARGV = userId
if redis.call('HDEL', KEYS[1], 'u:' .. ARGV[1]) == 1 then
    redis.call('HINCRBY', KEYS[1], 'issued', -1)
end
return 1
