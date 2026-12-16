package cn.campus.core.util;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.*;
import java.util.function.Supplier;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.transaction.support.*;

/**
 * Redis工具类
 * @author Qi Shao
 **/
public final class RedisUtil {
    private final StringRedisTemplate redis;
    private final ObjectMapper json;

    // 注入 Redis 模板和 JSON 序列化器
    public RedisUtil(StringRedisTemplate redis, ObjectMapper json) {
        this.redis = redis;
        this.json = json;
    }

    // 命中缓存返回，没命中就调 loader 加载、写缓存再返回
    public <T> List<T> list(String key, Class<T> type, Supplier<List<T>> loader) {
        String generation = redis.opsForValue().get(key);
        if (generation == null) {
            // 建一个代际标识，再 GET key 回来
            redis.opsForValue().setIfAbsent(key, UUID.randomUUID().toString(), Duration.ofMinutes(5));
            generation = redis.opsForValue().get(key);
        }
        // 如果还是 null， 极端并发或者异常，直接返回，不写缓存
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

    // 事务提交后失效缓存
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

    // 吊销 token
    public void revoke(String id, Duration ttl) {
        if (!ttl.isNegative() && !ttl.isZero())
            redis.opsForValue().set("campus:revoked:" + id, "1", ttl);
    }

    // 查询 token 是否被吊销
    public boolean revoked(String id) {
        return Boolean.TRUE.equals(redis.hasKey("campus:revoked:" + id));
    }
}
