-- 参数列表
-- 1.1优惠卷id
local voucherId = ARGV[1]
-- 1.2用户id
local userId = ARGV[2]

-- 2.数据库key
-- 库存key
local stockKey = 'seckill:stock:' .. voucherId
-- 订单key
local orderKey = 'seckill:order:' .. userId

-- 3.判断库存是否充足
if (tonumber(redis.call('get', stockKey)) <= 0) then
    -- 库存不足
    return 1
end
-- 4.判断用户是否重复抢购
if (redis.call('sismember', orderKey, userId) == 1) then
    -- 重复抢购
    return 2
 end
-- 5.扣减库存
redis.call('incrby', stockKey, -1)
-- 6.记录用户抢购
redis.call('sadd', orderKey, userId)
return 0