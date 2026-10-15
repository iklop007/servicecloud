package com.servicecloud.ticket.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class TicketActionRequest {

    /** 指派人 */
    private Long assigneeId;
    private String assigneeName;

    /** 操作备注(驳回原因/关闭说明等) */
    @Size(max = 500, message = "备注最长 500 字")
    private String remark;
}
