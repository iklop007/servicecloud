package com.servicecloud.workflow.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.servicecloud.common.model.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("wf_instance")
public class WorkflowInstance extends BaseEntity {

    private Long definitionId;
    private String definitionName;
    private Integer definitionVersion;
    private String bizType;
    private Long bizId;
    private String bizNo;
    private String summary;
    /** RUNNING/APPROVED/REJECTED */
    private String status;
    private String currentNodeId;
    private String currentNodeName;
    private LocalDateTime finishedAt;
}
