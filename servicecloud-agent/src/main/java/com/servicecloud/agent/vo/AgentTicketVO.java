package com.servicecloud.agent.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * Agent 侧工单视图(JSON 契约与 ticket 服务对齐, 类型解耦)
 */
@Data
public class AgentTicketVO {

    private Long id;
    private String no;
    private String title;
    private String status;
    private Integer priority;
    private String assigneeName;
    private Integer slaBreached;
    private LocalDateTime createdAt;
}
