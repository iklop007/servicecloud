package com.servicecloud.ticket.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.servicecloud.common.model.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("ticket_comment")
public class TicketComment extends BaseEntity {

    private Long ticketId;
    private Long userId;
    private String userName;
    private String content;
}
