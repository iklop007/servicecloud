package com.servicecloud.agent.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.servicecloud.common.model.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("agent_message")
public class AgentMessage extends BaseEntity {

    private Long sessionId;
    /** user/assistant/tool */
    private String role;
    private String content;
    /** 意图分类结果 */
    private String intent;
    /** 工具调用记录(JSON 数组) */
    private String toolCalls;
}
