package com.servicecloud.agent.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.servicecloud.common.model.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("agent_knowledge")
public class AgentKnowledge extends BaseEntity {

    private String category;
    private String title;
    private String content;
    /** 检索关键词, 逗号分隔 */
    private String keywords;
    private Integer status;
}
