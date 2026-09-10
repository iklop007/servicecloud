package com.servicecloud.infra.scheduler;

import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.apache.curator.framework.CuratorFramework;
import org.apache.curator.framework.CuratorFrameworkFactory;
import org.apache.curator.framework.recipes.locks.InterProcessMutex;
import org.apache.curator.retry.ExponentialBackoffRetry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * 基于 ZooKeeper 的 Leader 选举(生产环境)
 * <p>
 * InterProcessMutex 底层是临时顺序节点 + 监听前驱节点, 天然支持:
 * - 公平竞争: 按创建顺序依次获取
 * - 故障自动释放: 客户端会话断开后临时节点自动删除, 锁被后续节点接管
 * 会话超时依赖 Curator 自动重连, 重连期间持锁方法需能容忍重复执行(业务侧幂等)
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "servicecloud.zk.enabled", havingValue = "true")
public class ZookeeperLeaderElector implements LeaderElector {

    private static final String ROOT = "/servicecloud/leader";

    private final CuratorFramework client;
    private final Map<String, InterProcessMutex> mutexes = new ConcurrentHashMap<>();

    public ZookeeperLeaderElector(@Value("${servicecloud.zk.address:127.0.0.1:2181}") String address) {
        this.client = CuratorFrameworkFactory.builder()
                .connectString(address)
                .sessionTimeoutMs(15_000)
                .connectionTimeoutMs(5_000)
                .retryPolicy(new ExponentialBackoffRetry(1000, 3))
                .build();
        client.start();
    }

    @Override
    public boolean tryAcquire(String key, long leaseMillis) {
        try {
            InterProcessMutex mutex = mutexes.computeIfAbsent(key, k -> new InterProcessMutex(client, ROOT + "/" + k));
            // ZK 的租期语义由临时节点承载(会话断开即释放), leaseMillis 参数仅用于兼容接口
            return mutex.acquire(Math.min(leaseMillis, 2000), TimeUnit.MILLISECONDS);
        } catch (Exception e) {
            log.error("zk acquire failed, key={}", key, e);
            return false;
        }
    }

    @Override
    public boolean renew(String key, long leaseMillis) {
        // 持有期间会话保活由 Curator 负责, 无需显式续约
        return true;
    }

    @Override
    public void release(String key) {
        InterProcessMutex mutex = mutexes.get(key);
        if (mutex != null && mutex.isAcquiredInThisProcess()) {
            try {
                mutex.release();
            } catch (Exception e) {
                log.warn("zk release failed, key={}", key, e);
            }
        }
    }

    @PreDestroy
    public void shutdown() {
        client.close();
    }
}
