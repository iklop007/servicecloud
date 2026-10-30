package com.servicecloud.workflow.job;

import com.servicecloud.infra.push.PushGatewayClient;
import com.servicecloud.infra.scheduler.LeaderScheduler;
import com.servicecloud.workflow.entity.WorkflowTask;
import com.servicecloud.workflow.mapper.WorkflowTaskMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 审批超时催办: 待办超过阈值(默认 30 分钟)的任务向审批人推送提醒
 * 多实例部署由 Leader 选举保证单实例执行
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OverdueReminderJob {

    private final WorkflowTaskMapper taskMapper;
    private final LeaderScheduler leaderScheduler;
    private final PushGatewayClient pushClient;

    @Value("${servicecloud.workflow.remind-minutes:30}")
    private long remindMinutes;

    @Scheduled(fixedDelay = 60_000, initialDelay = 40_000)
    public void remind() {
        leaderScheduler.runIfLeader("wf-overdue-remind", 30_000, this::doRemind);
    }

    private void doRemind() {
        LocalDateTime deadline = LocalDateTime.now().minusMinutes(remindMinutes);
        List<WorkflowTask> overdue = taskMapper.selectOverdue(deadline);
        for (WorkflowTask task : overdue) {
            pushClient.push("tenant:" + task.getTenantId() + ":user:" + task.getApproverId(),
                    "workflow.remind",
                    Map.of("taskId", task.getId(), "nodeName", task.getNodeName(),
                            "message", "您有超过 " + remindMinutes + " 分钟未处理的审批任务, 请及时处理"));
        }
        if (!overdue.isEmpty()) {
            log.warn("overdue approval tasks: {}", overdue.size());
        }
    }
}
