package com.servicecloud.workflow.dsl;

import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 流程定义 DSL(轻量低代码引擎的模型层)
 * <pre>
 * {
 *   "name": "高优先级工单审批流",
 *   "description": "P0/P1 工单强制主管审批",
 *   "nodes": [
 *     {"id":"n1","type":"start","label":"开始"},
 *     {"id":"n2","type":"approval","label":"主管审批","config":{"approverType":"ROLE","approverValue":"MANAGER"}},
 *     {"id":"n3","type":"notify","label":"通知坐席","config":{"message":"审批通过, 请及时处理"}},
 *     {"id":"n4","type":"end","label":"结束"}
 *   ]
 * }
 * </pre>
 * 一期支持线性流转(start/approval/notify/end), 二期扩展条件分支与并行网关(见 docs/ai-agent-roadmap 同期的引擎演进计划)
 */
@Data
public class FlowDefinition {

    private String name;
    private String description;
    private List<FlowNode> nodes;

    @Data
    public static class FlowNode {
        /** 节点 ID, 流程内唯一 */
        private String id;
        /** start / approval / notify / end */
        private String type;
        private String label;
        /** 节点配置, 结构随类型: approval={approverType,approverValue} notify={message} */
        private Map<String, Object> config;
    }
}
