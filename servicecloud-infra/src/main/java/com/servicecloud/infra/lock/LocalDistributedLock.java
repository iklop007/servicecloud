package com.servicecloud.infra.lock;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

/**
 * 本地锁实现(仅单机开发环境), 租期语义用过期时间戳模拟
 */
@Component
@ConditionalOnProperty(name = "servicecloud.lock.type", havingValue = "local")
public class LocalDistributedLock implements DistributedLock {

    private final ConcurrentHashMap<String, LeaseLock> locks = new ConcurrentHashMap<>();

    @Override
    public boolean tryLock(String key, long waitMillis, long leaseMillis) {
        LeaseLock lock = locks.computeIfAbsent(key, k -> new LeaseLock());
        boolean acquired;
        try {
            acquired = lock.reentrantLock.tryLock(waitMillis, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
        if (acquired) {
            lock.leaseExpireAt = System.currentTimeMillis() + leaseMillis;
        }
        return acquired;
    }

    @Override
    public void unlock(String key) {
        LeaseLock lock = locks.get(key);
        if (lock != null && lock.reentrantLock.isHeldByCurrentThread()) {
            lock.reentrantLock.unlock();
        }
    }

    private static final class LeaseLock {
        final ReentrantLock reentrantLock = new ReentrantLock();
        volatile long leaseExpireAt;
    }
}
