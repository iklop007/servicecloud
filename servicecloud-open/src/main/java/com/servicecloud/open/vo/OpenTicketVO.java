package com.servicecloud.open.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 开放 API 工单视图(与 ticket 服务解耦, 字段按开放平台对外契约裁剪:
 * 不暴露内部 SLA 时限与处理人 ID 等敏感字段)
 */
@Data
public class OpenTicketVO {

    private Long id;
    private String no;
    private String title;
    private String description;
    private String categoryName;
    private Integer priority;
    private String status;
    private Integer slaBreached;
    private String assigneeName;
    private String creatorName;
    private String channel;
    private LocalDateTime createdAt;
    private LocalDateTime resolvedAt;
}
