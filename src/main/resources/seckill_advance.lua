-- 1. 参数
-- 1.1 优惠券id
local voucherId = ARGV[1]
-- 1.2 用户id
local userId = ARGV[2]

-- 2. 数据key
-- 2.1 库存key
local stockKey = 'seckill:stock:' .. voucherId
-- 2.2 订单key
local orderKey = 'seckill:order:' .. voucherId

-- 3. 脚本业务（Kafka 异步下单版：不再写入 Redis Stream）
-- 3.1 判断库存是否充足
local stock = tonumber(redis.call('get', stockKey))
if (not stock or stock <= 0) then
    -- 库存不足或未预热，返回1
    return 1
end

-- 3.2 判断用户是否已下单 SISMEMBER orderKey userId
if (redis.call('sismember', orderKey, userId) == 1) then
    -- 重复下单，返回2
    return 2
end

-- 3.3 扣减库存 incrby stockKey -1
redis.call('incrby', stockKey, -1)

-- 3.4 记录已下单用户 sadd orderKey userId
redis.call('sadd', orderKey, userId)

return 0
