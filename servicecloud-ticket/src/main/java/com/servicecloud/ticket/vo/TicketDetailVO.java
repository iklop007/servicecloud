package com.servicecloud.ticket.vo;

import com.servicecloud.ticket.entity.TicketComment;
import com.servicecloud.ticket.entity.TicketLog;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

@Data
@EqualsAndHashCode(callSuper = true)
public class TicketDetailVO extends TicketVO {

    /** 时间线(倒序) */
    private List<TicketLog> logs;

    /** 评论(正序) */
    private List<TicketComment> comments;

    /** 当前状态可执行的操作 */
    private java.util.Set<String> availableActions;
}
