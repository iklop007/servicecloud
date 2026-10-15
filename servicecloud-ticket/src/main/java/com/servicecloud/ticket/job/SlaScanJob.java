package com.servicecloud.ticket.job;

import com.servicecloud.common.context.Constants;
import com.servicecloud.infra.event.DomainEvent;
import com.servicecloud.infra.event.EventPublisher;
import com.servicecloud.infra.push.PushGatewayClient;
import com.servicecloud.infra.scheduler.LeaderScheduler;
import com.servicecloud.ticket.entity.Ticket;
import com.servicecloud.ticket.mapper.TicketMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * SLA 巡检任务: 扫描响应/解决超时工单, 标记违约并升级优先级
 * <p>
 * 分布式安全: 多实例部署时通过 Leader 选举保证同一时刻仅一个实例扫描,
 * 避免重复升级与重复通知; 生产启用 ZK 选举, 无 ZK 环境降级数据库选举
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SlaScanJob {

    private final TicketMapper ticketMapper;
    private final LeaderScheduler leaderScheduler;
    private final EventPublisher eventPublisher;
    private final PushGatewayClient pushClient;

    @Scheduled(fixedDelay = 30_000, initialDelay = 20_000)
    public void scan() {
        leaderScheduler.runIfLeader("sla-scan", 20_000, this::doScan);
    }

    private void doScan() {
        List<Ticket> dueTickets = ticketMapper.selectSlaDue(LocalDateTime.now());
        if (dueTickets.isEmpty()) {
            return;
        }
        for (Ticket ticket : dueTickets) {
            ticket.setSlaBreached(1);
            // 违约自动升级优先级, 提升服务补救资源
            if (ticket.getPriority() > 0) {
                ticket.setPriority(ticket.getPriority() - 1);
            }
            ticketMapper.updateById(ticket);

            eventPublisher.publish(new DomainEvent(
                    Constants.EVENT_TOPIC_TICKET, "ticket.slaBreached", String.valueOf(ticket.getId()),
                    ticket.getTenantId(), ticket, LocalDateTime.now()));
            pushClient.push("tenant:" + ticket.getTenantId(), "ticket.slaBreached",
                    Map.of("ticketId", ticket.getId(), "no", ticket.getNo(),
                            "message", "工单 " + ticket.getNo() + " 已超时, 优先级自动升级"));
        }
        log.warn("sla scan: {} tickets breached", dueTickets.size());
    }
}
