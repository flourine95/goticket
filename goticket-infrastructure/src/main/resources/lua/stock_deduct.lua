local stockKey = KEYS[1]
local buyQuantity = tonumber(ARGV[1])

local currentStock = tonumber(redis.call('get', stockKey))

if not currentStock or currentStock < buyQuantity then
    return -1
end

local remainingStock = redis.call('decrby', stockKey, buyQuantity)
return remainingStock
