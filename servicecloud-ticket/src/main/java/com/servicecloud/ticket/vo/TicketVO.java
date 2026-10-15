package com.servicecloud.ticket.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class TicketVO {

    private Long id;
    private String no;
    private String title;
    private String description;
    private Long categoryId;
    private String categoryName;
    private Integer priority;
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
    private String channel;
    private Long commentCount;
    private LocalDateTime createdAt;
}
