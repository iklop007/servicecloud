package com.servicecloud.ticket.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.servicecloud.common.model.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("ticket")
public class Ticket extends BaseEntity {

    private String no;
    private String title;
    private String description;
    private Long categoryId;
    private String categoryName;
    /** 0=P0 1=P1 2=P2 3=P3 */
    private Integer priority;
    /** PENDING/APPROVING/PROCESSING/RESOLVED/CLOSED */
    private String status;
    private Integer slaBreached;
    private LocalDateTime respondDueAt;
    private LocalDateTime resolveDueAt;
    private LocalDateTime respondedAt;
    private LocalDateTime resolvedAt;
    private Long assigneeId;
    private String assigneeName;
    private Long creatorId;
    private String creatorName;
    /** WEB/API/AGENT */
    private String channel;
}
