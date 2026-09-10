package com.servicecloud.infra.event;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 领域事件载体, 事件在事务提交后发布(见 {@link EventPublisher})
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DomainEvent {

    /** 主题, 对应 Kafka topic(生产) / 本地总线路由(开发) */
    private String topic;

    /** 事件类型, 如 ticket.created / ticket.assigned */
    private String type;

    /** 业务主键, 用于分区与消费端幂等 */
    private String key;

    private Long tenantId;

    /** 事件内容 */
    private Object payload;

    private LocalDateTime occurredAt;
}
