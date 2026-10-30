package com.servicecloud.workflow.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.servicecloud.common.model.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("wf_definition")
public class WorkflowDefinition extends BaseEntity {

    private String code;
    private String name;
    private Integer version;
    /** DRAFT/PUBLISHED/DISABLED */
    private String status;
    private String description;
    private String definitionJson;
    private LocalDateTime publishedAt;
}
