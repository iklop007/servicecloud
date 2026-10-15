package com.servicecloud.ticket.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.servicecloud.infra.cache.CacheService;
import com.servicecloud.infra.cache.HotKeyDetector;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.function.Supplier;

/**
 * 热 Key 本地前置缓存: 高频 key(如工单分类列表)检测到热点后,
 * 提升到 JVM 本地缓存(1s 短 TTL), 热点消退后自动回落到 Redis, 两级缓存按需生效
 */
@Component
@RequiredArgsConstructor
public class HotKeyLocalCache {

    private final HotKeyDetector detector;
    private final CacheService cacheService;

    private final Cache<String, Object> local = Caffeine.newBuilder()
            .maximumSize(512)
            .expireAfterWrite(Duration.ofSeconds(1))
            .build();

    @SuppressWarnings("unchecked")
    public <T> T getOrLoad(String hotKey, String cacheKey, Class<T> type,
                           Duration ttl, Supplier<T> loader) {
        if (detector.record(hotKey)) {
            Object cached = local.getIfPresent(cacheKey);
            if (cached != null) {
                return (T) cached;
            }
            T loaded = loader.get();
            local.put(cacheKey, loaded);
            return loaded;
        }
        return cacheService.getOrLoad(cacheKey, type, ttl, loader, Duration.ofSeconds(10));
    }
}
