package com.servicecloud.ticket.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.servicecloud.common.model.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("ticket_category")
public class TicketCategory extends BaseEntity {

    private String name;
    private Integer defaultPriority;
    private Integer sort;
}
