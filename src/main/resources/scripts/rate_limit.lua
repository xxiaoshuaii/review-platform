-- 基于 Redis SortedSet 的滑动窗口限流
-- KEYS[1]   限流 key
-- ARGV[1]   窗口大小(毫秒)
-- ARGV[2]   窗口内最大请求数
-- ARGV[3]   当前时间戳(毫秒)，由客户端传入避免时钟漂移
-- 返回      1=放行，0=拦截

local key       = KEYS[1]
local window    = tonumber(ARGV[1])
local maxReq    = tonumber(ARGV[2])
local now       = tonumber(ARGV[3])
local minScore  = now - window

-- 1. 清理窗口外的旧请求
redis.call('ZREMRANGEBYSCORE', key, 0, minScore)

-- 2. 统计当前窗口内请求数
local count = redis.call('ZCARD', key)
if count >= maxReq then
    return 0
end

-- 3. 记录本次请求（score = 时间戳，member 用时间戳保证唯一）
redis.call('ZADD', key, now, now .. '-' .. math.random(100000))
redis.call('PEXPIRE', key, window)
return 1
