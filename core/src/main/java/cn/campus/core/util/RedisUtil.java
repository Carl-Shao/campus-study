package cn.campus.core.util;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.*;
import java.util.function.Supplier;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.transaction.support.*;

public final class RedisUtil {
    private final StringRedisTemplate redis;
    private final ObjectMapper json;

    public RedisUtil(StringRedisTemplate redis, ObjectMapper json) {
        this.redis = redis;
        this.json = json;
    }

    // Read under a generation key: a slow fill cannot republish into the new generation.
    public <T> List<T> list(String key, Class<T> type, Supplier<List<T>> loader) {
        String generation = redis.opsForValue().get(key);
        if (generation == null) {
            redis.opsForValue().setIfAbsent(key, UUID.randomUUID().toString(), Duration.ofMinutes(5));
            generation = redis.opsForValue().get(key);
        }
        if (generation == null) return loader.get();
        String version = key + ":" + generation;
        String cached = redis.opsForValue().get(version);
        try {
            if (cached != null)
                return json.readValue(
                        cached, json.getTypeFactory().constructCollectionType(List.class, type));
            List<T> value = loader.get();
            redis.opsForValue().set(version, json.writeValueAsString(value), Duration.ofSeconds(60));
            return value;
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException("缓存序列化失败", e);
        }
    }

    public void invalidateAfterCommit(String key) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            redis.delete(key);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    public void afterCommit() {
                        redis.delete(key);
                    }
                });
    }

    public void revoke(String id, Duration ttl) {
        if (!ttl.isNegative() && !ttl.isZero())
            redis.opsForValue().set("campus:revoked:" + id, "1", ttl);
    }

    public boolean revoked(String id) {
        return Boolean.TRUE.equals(redis.hasKey("campus:revoked:" + id));
    }
}
