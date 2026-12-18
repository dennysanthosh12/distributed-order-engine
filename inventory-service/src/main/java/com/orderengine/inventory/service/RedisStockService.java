package com.orderengine.inventory.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.Collections;

@Service
public class RedisStockService {

    private static final Logger log = LoggerFactory.getLogger(RedisStockService.class);
    private static final String STOCK_KEY_PREFIX = "inventory:available:";

    private static final String RESERVE_LUA = """
            local current = redis.call('GET', KEYS[1])
            if not current then
                return -1
            end
            local avail = tonumber(current)
            local qty = tonumber(ARGV[1])
            if avail < qty then
                return 0
            end
            redis.call('DECRBY', KEYS[1], qty)
            return 1
            """;

    private final StringRedisTemplate redisTemplate;
    private final DefaultRedisScript<Long> reserveScript;

    public RedisStockService(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
        this.reserveScript = new DefaultRedisScript<>(RESERVE_LUA, Long.class);
    }

    public void syncAvailableStock(String skuId, long availableQuantity) {
        try {
            redisTemplate.opsForValue().set(STOCK_KEY_PREFIX + skuId, String.valueOf(availableQuantity));
        } catch (Exception ex) {
            log.warn("Redis sync failed for skuId={} (falling back to Postgres): {}", skuId, ex.getMessage());
        }
    }

    /**
     * @return 1 if reserved in Redis, 0 if insufficient stock in Redis, -1 if key missing / Redis unavailable
     */
    public long tryFastReserve(String skuId, int quantity) {
        try {
            Long result = redisTemplate.execute(
                    reserveScript,
                    Collections.singletonList(STOCK_KEY_PREFIX + skuId),
                    String.valueOf(quantity)
            );
            return result != null ? result : -1L;
        } catch (Exception ex) {
            log.warn("Redis fast-path reserve failed for skuId={} (falling back to Postgres): {}", skuId, ex.getMessage());
            return -1L;
        }
    }

    public void releaseStock(String skuId, int quantity) {
        try {
            redisTemplate.opsForValue().increment(STOCK_KEY_PREFIX + skuId, quantity);
        } catch (Exception ex) {
            log.warn("Redis release failed for skuId={}: {}", skuId, ex.getMessage());
        }
    }
}
