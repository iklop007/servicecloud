package com.servicecloud.infra.scheduler;

/**
 * 分布式调度 Leader 选举抽象
 * <p>
 * 场景: SLA 巡检、审批超时催办等定时任务, 多实例部署时同一时刻只允许一个实例执行
 * 实现: ZooKeeper(生产) / 数据库锁(无 ZK 环境的降级方案)
 */
public interface LeaderElector {

    /**
     * 尝试获取执行权
     *
     * @param key         任务标识, 如 "sla-scan"
     * @param leaseMillis 租期, 到期未续约自动失效(进程崩溃后任务可被其他实例接管)
     */
    boolean tryAcquire(String key, long leaseMillis);

    /** 续约, 仅持有者调用 */
    boolean renew(String key, long leaseMillis);

    /** 释放执行权 */
    void release(String key);
}
