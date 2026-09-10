package com.servicecloud.infra.lock;

import lombok.RequiredArgsConstructor;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/**
 * Redisson 分布式锁实现
 * 注意: 显式指定 leaseMillis 时不触发看门狗; leaseMillis &lt;= 0 时使用看门狗自动续期(默认 30s 周期)
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "servicecloud.lock.type", havingValue = "redis", matchIfMissing = true)
public class RedisDistributedLock implements DistributedLock {

    private static final String KEY_PREFIX = "sc:lock:";

    private final RedissonClient redisson;

    @Override
    public boolean tryLock(String key, long waitMillis, long leaseMillis) {
        RLock lock = redisson.getLock(KEY_PREFIX + key);
        try {
            if (leaseMillis <= 0) {
                return lock.tryLock(waitMillis, TimeUnit.MILLISECONDS);
            }
            return lock.tryLock(waitMillis, leaseMillis, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    @Override
    public void unlock(String key) {
        RLock lock = redisson.getLock(KEY_PREFIX + key);
        if (lock.isHeldByCurrentThread()) {
            lock.unlock();
        }
    }
}
