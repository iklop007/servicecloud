package com.servicecloud.ticket.dto;

import lombok.Data;

@Data
public class TicketQuery {

    private String keyword;
    private String status;
    private Integer priority;
    private Long categoryId;
    private Long assigneeId;
    private Long creatorId;
    private long page = 1;
    private long size = 10;
}
