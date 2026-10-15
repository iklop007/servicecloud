package com.servicecloud.ticket.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class TicketCreateRequest {

    @NotBlank(message = "标题不能为空")
    @Size(max = 200, message = "标题最长 200 字")
    private String title;

    @Size(max = 5000, message = "描述最长 5000 字")
    private String description;

    private Long categoryId;

    /** 0=P0 1=P1 2=P2 3=P3, 缺省取分类默认优先级 */
    private Integer priority;

    /** 建议分类(AI 助手推荐, 仅记录) */
    private Long suggestedCategoryId;
}
