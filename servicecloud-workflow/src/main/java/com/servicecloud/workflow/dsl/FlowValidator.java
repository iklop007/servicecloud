package com.servicecloud.workflow.dsl;

import com.servicecloud.common.core.BizException;
import com.servicecloud.common.core.ErrorCode;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 流程定义校验: 发布前静态校验 DSL 合法性, 拦截"跑不起来"的流程
 */
public final class FlowValidator {

    private FlowValidator() {
    }

    public static void validate(FlowDefinition flow) {
        if (flow == null || flow.getNodes() == null || flow.getNodes().isEmpty()) {
            throw new BizException(ErrorCode.WORKFLOW_DEF_INVALID, "流程至少包含一个节点");
        }
        List<FlowDefinition.FlowNode> nodes = flow.getNodes();
        if (!"start".equals(nodes.get(0).getType())) {
            throw new BizException(ErrorCode.WORKFLOW_DEF_INVALID, "首个节点必须是 start");
        }
        if (!"end".equals(nodes.get(nodes.size() - 1).getType())) {
            throw new BizException(ErrorCode.WORKFLOW_DEF_INVALID, "最后一个节点必须是 end");
        }
        Set<String> ids = new HashSet<>();
        for (FlowDefinition.FlowNode node : nodes) {
            if (node.getId() == null || node.getId().isBlank()) {
                throw new BizException(ErrorCode.WORKFLOW_DEF_INVALID, "节点缺少 id");
            }
            if (!ids.add(node.getId())) {
                throw new BizException(ErrorCode.WORKFLOW_DEF_INVALID, "节点 id 重复: " + node.getId());
            }
            if ("approval".equals(node.getType())) {
                var config = node.getConfig();
                if (config == null || !"ROLE".equals(config.get("approverType"))
                        || config.get("approverValue") == null) {
                    throw new BizException(ErrorCode.WORKFLOW_DEF_INVALID,
                            "审批节点 " + node.getLabel() + " 需配置 approverType=ROLE 与 approverValue");
                }
            }
        }
    }
}
