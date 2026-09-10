package com.servicecloud.infra.lock;

/**
 * 分布式锁抽象: redis(Redisson, 看门狗自动续期) / local(单机 ReentrantLock, 仅开发环境)
 */
public interface DistributedLock {

    /**
     * @param waitMillis  等待获取锁的最长时间
     * @param leaseMillis 锁租期, 到期自动释放(防止持锁进程宕机死锁)
     */
    boolean tryLock(String key, long waitMillis, long leaseMillis);

    void unlock(String key);
}
