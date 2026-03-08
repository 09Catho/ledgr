package io.ledgr.idempotency;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
public class IdempotencyService {

    private final RedisTemplate<String, Object> redisTemplate;

    public IdempotencyService(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public boolean lock(String key) {
        return Boolean.TRUE.equals(redisTemplate.opsForValue().setIfAbsent("lock:" + key, "locked", Duration.ofMinutes(1)));
    }

    public void unlock(String key) {
        redisTemplate.delete("lock:" + key);
    }

    public Object getResult(String key) {
        return redisTemplate.opsForValue().get("idempotency:" + key);
    }

    public void cacheResult(String key, Object result) {
        redisTemplate.opsForValue().set("idempotency:" + key, result, Duration.ofHours(24));
    }
}