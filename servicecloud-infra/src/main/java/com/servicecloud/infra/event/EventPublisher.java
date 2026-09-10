package com.servicecloud.infra.event;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 事件发布器: 事务提交后发布事件
 * <p>
 * 为什么必须 afterCommit: 订阅方可能立即反查业务数据(如工单创建事件触发流程启动),
 * 事务未提交时订阅方读不到, 造成偶发"事件到了数据没到"的诡异问题;
 * 无事务环境(定时任务等)直接发布
 */
@Component
@RequiredArgsConstructor
public class EventPublisher {

    private final EventBus eventBus;

    public void publishAfterCommit(DomainEvent event) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    eventBus.publish(event);
                }
            });
        } else {
            eventBus.publish(event);
        }
    }

    /** 不依赖事务上下文, 立即发布 */
    public void publish(DomainEvent event) {
        eventBus.publish(event);
    }
}
