-- DB 값으로 채우기. KEYS[1] = coupon:gate:{couponId}, ARGV = ttl(ms), total, opensAt, expiresAt, 이미 받은 userId...
if redis.call('EXISTS', KEYS[1]) == 1 then return 0 end

redis.call('HSET', KEYS[1], 'total', ARGV[2], 'opensAt', ARGV[3], 'expiresAt', ARGV[4], 'issued', #ARGV - 4)
for i = 5, #ARGV do
    redis.call('HSET', KEYS[1], 'u:' .. ARGV[i], 1)
end
redis.call('PEXPIRE', KEYS[1], ARGV[1])
return 1
