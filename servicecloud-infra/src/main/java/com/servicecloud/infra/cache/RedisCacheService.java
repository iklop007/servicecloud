package com.servicecloud.infra.cache;

import com.servicecloud.common.util.JsonUtils;
import lombok.RequiredArgsConstructor;
import org.redisson.api.RBucket;
import org.redisson.api.RedissonClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

/**
 * Redis 缓存实现(Redisson), 生产默认
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "servicecloud.cache.type", havingValue = "redis", matchIfMissing = true)
public class RedisCacheService implements CacheService {

    private static final String KEY_PREFIX = "sc:cache:";

    private final RedissonClient redisson;

    @Override
    public void put(String key, Object value, Duration ttl) {
        RBucket<String> bucket = redisson.getBucket(KEY_PREFIX + key);
        bucket.set(JsonUtils.toJson(value), jitter(ttl).toMillis(), TimeUnit.MILLISECONDS);
    }

    @Override
    public <T> T get(String key, Class<T> type) {
        String json = redisson.<String>getBucket(KEY_PREFIX + key).get();
        if (json == null) {
            return null;
        }
        return unwrap(JsonUtils.fromJson(json, type), type);
    }

    @Override
    public void delete(String key) {
        redisson.getBucket(KEY_PREFIX + key).delete();
    }

    @Override
    public long increment(String key, Duration ttl) {
        var counter = redisson.getAtomicLong(KEY_PREFIX + key);
        long value = counter.incrementAndGet();
        if (value == 1) {
            counter.expire(jitter(ttl));
        }
        return value;
    }

    @Override
    public boolean setIfAbsent(String key, String value, Duration ttl) {
        return redisson.getBucket(KEY_PREFIX + key)
                .trySet(value, jitter(ttl).toMillis(), TimeUnit.MILLISECONDS);
    }

    /** TTL 随机抖动 ±10%, 防止批量缓存同时过期引发雪崩 */
    private Duration jitter(Duration ttl) {
        double factor = 0.9 + ThreadLocalRandom.current().nextDouble() * 0.2;
        return Duration.ofMillis((long) (ttl.toMillis() * factor));
    }
}
