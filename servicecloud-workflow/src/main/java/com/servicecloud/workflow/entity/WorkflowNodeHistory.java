package com.servicecloud.workflow.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.servicecloud.common.model.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("wf_node_history")
public class WorkflowNodeHistory extends BaseEntity {

    private Long instanceId;
    private String nodeId;
    private String nodeName;
    /** start/approval/notify/end */
    private String nodeType;
    /** ACTIVE/COMPLETED/REJECTED/SKIPPED */
    private String status;
    private Long executorId;
    private String executorName;
    private String comment;
}
