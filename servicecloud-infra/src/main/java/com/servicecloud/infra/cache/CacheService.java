package com.servicecloud.infra.cache;

import java.time.Duration;
import java.util.function.Supplier;

/**
 * 缓存抽象: 本地(local: Caffeine)与分布式(redis: Redisson)两套实现, 按配置切换
 * <p>
 * getOrLoad 统一处理三大经典问题:
 * 1. 缓存穿透: 空值也缓存(短 TTL 兜底), 极端场景可叠加布隆过滤器
 * 2. 缓存击穿: 基于 {@link SingleFlight} 的互斥重建, 同一 key 并发请求只回源一次
 * 3. 缓存雪崩: 实现层对 TTL 做随机抖动(±10%), 避免批量同时过期
 */
public interface CacheService {

    void put(String key, Object value, Duration ttl);

    <T> T get(String key, Class<T> type);

    void delete(String key);

    /** 原子自增, 返回自增后的值(限流计数、热key统计等场景) */
    long increment(String key, Duration ttl);

    /** 原子性设置, key 已存在返回 false(幂等、防重放场景) */
    boolean setIfAbsent(String key, String value, Duration ttl);

    /**
     * 读穿模式: 缓存未命中时回源加载并写入缓存
     *
     * @param nullTtl 空值缓存时间, 防止缓存穿透; 为 null 表示不缓存空值
     */
    default <T> T getOrLoad(String key, Class<T> type, Duration ttl,
                            Supplier<T> loader, Duration nullTtl) {
        T cached = get(key, type);
        if (cached != null) {
            return cached;
        }
        T loaded = SingleFlight.execute("load:" + key, loader);
        if (loaded != null) {
            put(key, loaded, ttl);
        } else if (nullTtl != null) {
            put(key, NULL_MARK, nullTtl);
        }
        return loaded;
    }

    /** 空值缓存的占位标记, 避免空值缓存与真实值混淆 */
    Object NULL_MARK = new Object();

    @SuppressWarnings("unchecked")
    default <T> T unwrap(Object value, Class<T> type) {
        if (value == null || value == NULL_MARK) {
            return null;
        }
        return (T) value;
    }
}
