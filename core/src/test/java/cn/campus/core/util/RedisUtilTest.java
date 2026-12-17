package cn.campus.core.util;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.transaction.support.TransactionSynchronizationManager;

public class RedisUtilTest {
    private StringRedisTemplate redis;
    private ValueOperations<String, String> ops;
    private RedisUtil redisUtil;

    @SuppressWarnings("unchecked")
    @BeforeEach
    public void setUp() {
        redis = mock(StringRedisTemplate.class);
        ops = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(ops);
        redisUtil = new RedisUtil(redis, new ObjectMapper());
    }

    @AfterEach
    public void tearDown() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    public void listCacheHitTest() {
        when(ops.get("key")).thenReturn("gen");
        when(ops.get("key:gen")).thenReturn("[\"a\",\"b\"]");
        AtomicInteger loaderCalls = new AtomicInteger();

        List<String> result =
                redisUtil.list("key", String.class, () -> {
                    loaderCalls.incrementAndGet();
                    return List.of("loaded");
                });

        assertEquals(List.of("a", "b"), result);
        assertEquals(0, loaderCalls.get());
    }

    @Test
    public void listCacheMissWritesCacheTest() {
        when(ops.get("key")).thenReturn(null, "gen");
        when(ops.get("key:gen")).thenReturn(null);
        AtomicInteger loaderCalls = new AtomicInteger();

        List<String> result =
                redisUtil.list("key", String.class, () -> {
                    loaderCalls.incrementAndGet();
                    return List.of("a", "b");
                });

        assertEquals(List.of("a", "b"), result);
        assertEquals(1, loaderCalls.get());
        verify(ops).setIfAbsent(eq("key"), anyString(), eq(Duration.ofMinutes(5)));
        verify(ops).set("key:gen", "[\"a\",\"b\"]", Duration.ofSeconds(60));
    }

    @Test
    public void listWithoutGenerationReturnsLoaderResultTest() {
        when(ops.get("key")).thenReturn(null);
        AtomicInteger loaderCalls = new AtomicInteger();

        List<Integer> result =
                redisUtil.list("key", Integer.class, () -> {
                    loaderCalls.incrementAndGet();
                    return List.of(1, 2);
                });

        assertEquals(List.of(1, 2), result);
        assertEquals(1, loaderCalls.get());
        verify(ops, never()).set(anyString(), anyString(), any(Duration.class));
    }

    @Test
    public void invalidateAfterCommitWithoutTransactionTest() {
        redisUtil.invalidateAfterCommit("key");
        verify(redis).delete("key");
    }

    @Test
    public void invalidateAfterCommitWithTransactionTest() {
        TransactionSynchronizationManager.initSynchronization();
        redisUtil.invalidateAfterCommit("key");
        verify(redis, never()).delete("key");
        TransactionSynchronizationManager.getSynchronizations().forEach(s -> s.afterCommit());
        verify(redis).delete("key");
    }

    @Test
    public void revokeAndRevokedTest() {
        redisUtil.revoke("token-1", Duration.ofMinutes(10));
        verify(ops).set("campus:revoked:token-1", "1", Duration.ofMinutes(10));

        redisUtil.revoke("token-1", Duration.ZERO);
        redisUtil.revoke("token-1", Duration.ofSeconds(-1));
        verify(ops, times(1)).set(anyString(), anyString(), any(Duration.class));

        when(redis.hasKey("campus:revoked:token-1")).thenReturn(true);
        assertTrue(redisUtil.revoked("token-1"));
        when(redis.hasKey("campus:revoked:token-2")).thenReturn(null);
        assertFalse(redisUtil.revoked("token-2"));
    }
}
