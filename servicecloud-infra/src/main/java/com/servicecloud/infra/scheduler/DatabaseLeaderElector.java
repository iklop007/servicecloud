package com.servicecloud.infra.scheduler;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 基于数据库的 Leader 选举(无 ZK 环境的降级方案)
 * <p>
 * 抢占: 先删除过期租约再插入自己(两步非原子, 但插入有唯一键兜底,
 * 并发场景最多一方成功); 续约: 更新过期时间; 释放: 删除自身记录
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "servicecloud.zk.enabled", havingValue = "false", matchIfMissing = true)
public class DatabaseLeaderElector implements LeaderElector {

    private final JdbcTemplate jdbcTemplate;
    private final String holder = UUID.randomUUID().toString();

    @Override
    public boolean tryAcquire(String key, long leaseMillis) {
        jdbcTemplate.update(
                "DELETE FROM sys_leader_lock WHERE lock_key = ? AND expire_at < ?",
                key, LocalDateTime.now());
        try {
            jdbcTemplate.update(
                    "INSERT INTO sys_leader_lock(lock_key, holder, expire_at) VALUES (?, ?, ?)",
                    key, holder, LocalDateTime.now().plusSeconds(leaseMillis / 1000));
            return true;
        } catch (DuplicateKeyException e) {
            return false;
        }
    }

    @Override
    public boolean renew(String key, long leaseMillis) {
        int updated = jdbcTemplate.update(
                "UPDATE sys_leader_lock SET expire_at = ? WHERE lock_key = ? AND holder = ?",
                LocalDateTime.now().plusSeconds(leaseMillis / 1000), key, holder);
        return updated > 0;
    }

    @Override
    public void release(String key) {
        jdbcTemplate.update("DELETE FROM sys_leader_lock WHERE lock_key = ? AND holder = ?", key, holder);
    }
}
