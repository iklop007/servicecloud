package com.servicecloud.infra.cache;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 本地缓存实现(Caffeine), 单机开发/测试环境使用
 * 带过期时间的 Entry 存于 Caffeine, 读取时校验业务过期时间
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "servicecloud.cache.type", havingValue = "local")
public class LocalCacheService implements CacheService {

    private final Cache<String, Object> cache = Caffeine.newBuilder()
            .maximumSize(50_000)
            .build();

    @Override
    public void put(String key, Object value, Duration ttl) {
        cache.put(key, new Entry(value, System.currentTimeMillis() + jitter(ttl).toMillis()));
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T get(String key, Class<T> type) {
        Entry entry = (Entry) cache.getIfPresent(key);
        if (entry == null) {
            return null;
        }
        if (entry.expireAt < System.currentTimeMillis()) {
            cache.invalidate(key);
            return null;
        }
        return unwrap(entry.value, type);
    }

    @Override
    public void delete(String key) {
        cache.invalidate(key);
    }

    @Override
    public long increment(String key, Duration ttl) {
        return counter(key, ttl).incrementAndGet();
    }

    @Override
    public boolean setIfAbsent(String key, String value, Duration ttl) {
        return counter(key, ttl).compareAndSet(0, 1);
    }

    private AtomicCounter counter(String key, Duration ttl) {
        AtomicCounter c = (AtomicCounter) cache.get(key, k -> new AtomicCounter());
        return c;
    }

    private Duration jitter(Duration ttl) {
        double factor = 0.9 + ThreadLocalRandom.current().nextDouble() * 0.2;
        return Duration.ofMillis((long) (ttl.toMillis() * factor));
    }

    private record Entry(Object value, long expireAt) {
    }

    /** 简化原子计数: 本地场景用 CAS 模拟 setIfAbsent 语义, 生产使用 Redis 原子命令 */
    private static final class AtomicCounter extends java.util.concurrent.atomic.AtomicLong {
    }
}
