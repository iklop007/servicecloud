package com.servicecloud.workflow.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.servicecloud.common.model.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("wf_task")
public class WorkflowTask extends BaseEntity {

    private Long instanceId;
    private String nodeId;
    private String nodeName;
    private Long approverId;
    private String approverName;
    /** PENDING/APPROVED/REJECTED */
    private String status;
    private String comment;
    private Long handledById;
    private String handledByName;
    private LocalDateTime handledAt;
}
