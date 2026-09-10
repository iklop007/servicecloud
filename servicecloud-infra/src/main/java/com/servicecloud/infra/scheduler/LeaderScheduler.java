package com.servicecloud.infra.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 定时任务 Leader 执行器: 抢到执行权的实例才执行任务, 执行完立即释放
 * <p>
 * 长任务(执行时间超过租期)需在任务内周期 renew, 或按批次处理缩短单次租期;
 * 单次执行超过租期的风险是任务被另一实例重复执行, 业务侧需保证幂等
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LeaderScheduler {

    private final LeaderElector leaderElector;

    /**
     * @return 本实例是否实际执行了任务
     */
    public boolean runIfLeader(String taskKey, long leaseMillis, Runnable task) {
        if (!leaderElector.tryAcquire(taskKey, leaseMillis)) {
            return false;
        }
        try {
            task.run();
            return true;
        } catch (Exception e) {
            log.error("leader task failed, key={}", taskKey, e);
            return true;
        } finally {
            leaderElector.release(taskKey);
        }
    }
}
