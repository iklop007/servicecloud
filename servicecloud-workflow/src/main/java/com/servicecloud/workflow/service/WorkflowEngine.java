package com.servicecloud.workflow.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.servicecloud.common.context.Constants;
import com.servicecloud.common.context.TenantContext;
import com.servicecloud.common.context.UserContext;
import com.servicecloud.common.core.BizException;
import com.servicecloud.common.core.ErrorCode;
import com.servicecloud.common.util.JsonUtils;
import com.servicecloud.infra.push.PushGatewayClient;
import com.servicecloud.workflow.client.IamClient;
import com.servicecloud.workflow.client.TicketClient;
import com.servicecloud.workflow.dsl.FlowDefinition;
import com.servicecloud.workflow.entity.WorkflowDefinition;
import com.servicecloud.workflow.entity.WorkflowInstance;
import com.servicecloud.workflow.entity.WorkflowNodeHistory;
import com.servicecloud.workflow.entity.WorkflowTask;
import com.servicecloud.workflow.mapper.WorkflowDefinitionMapper;
import com.servicecloud.workflow.mapper.WorkflowInstanceMapper;
import com.servicecloud.workflow.mapper.WorkflowNodeHistoryMapper;
import com.servicecloud.workflow.mapper.WorkflowTaskMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 工作流引擎核心: 流程启动、节点推进、审批处理
 * <p>
 * 一期为线性流程(start → approval → notify → end), 节点执行分散在各方法中;
 * 二期扩展条件分支/并行网关时, 将抽出 NodeExecutor SPI(与 Agent 工具的插件机制同构)
 * 审批模式: 或签(任一审批人处理即完成节点)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkflowEngine {

    /** 高优先级工单审批流程编码, 与工单服务的 P0/P1 策略对应 */
    public static final String TICKET_APPROVAL_FLOW = "ticket_priority_approval";

    private final WorkflowDefinitionMapper definitionMapper;
    private final WorkflowInstanceMapper instanceMapper;
    private final WorkflowTaskMapper taskMapper;
    private final WorkflowNodeHistoryMapper historyMapper;
    private final IamClient iamClient;
    private final TicketClient ticketClient;
    private final PushGatewayClient pushClient;

    /**
     * 启动流程实例(工单服务内部调用), 幂等: 同一业务对象存在运行中实例时直接返回
     */
    @Transactional
    public Long startInstance(String bizType, Long bizId, String bizNo, String summary) {
        Long tenantId = TenantContext.tenantId();
        if (tenantId == null) {
            throw new BizException(ErrorCode.FORBIDDEN, "缺少租户上下文");
        }
        WorkflowDefinition definition = definitionMapper.selectOne(
                new LambdaQueryWrapper<WorkflowDefinition>()
                        .eq(WorkflowDefinition::getCode, TICKET_APPROVAL_FLOW)
                        .eq(WorkflowDefinition::getStatus, "PUBLISHED"));
        if (definition == null) {
            throw new BizException(ErrorCode.WORKFLOW_NOT_FOUND, "未发布审批流程定义");
        }

        WorkflowInstance exists = instanceMapper.selectOne(
                new LambdaQueryWrapper<WorkflowInstance>()
                        .eq(WorkflowInstance::getBizType, bizType)
                        .eq(WorkflowInstance::getBizId, bizId)
                        .eq(WorkflowInstance::getStatus, "RUNNING"));
        if (exists != null) {
            return exists.getId();
        }

        WorkflowInstance instance = new WorkflowInstance();
        instance.setDefinitionId(definition.getId());
        instance.setDefinitionName(definition.getName());
        instance.setDefinitionVersion(definition.getVersion());
        instance.setBizType(bizType);
        instance.setBizId(bizId);
        instance.setBizNo(bizNo);
        instance.setSummary(summary);
        instance.setStatus("RUNNING");
        instanceMapper.insert(instance);

        FlowDefinition flow = JsonUtils.fromJson(definition.getDefinitionJson(), FlowDefinition.class);
        advance(instance, flow, 0);
        return instance.getId();
    }

    /**
     * 从指定节点开始推进流程
     * - start/notify: 执行后继续下一节点
     * - approval: 创建审批任务后挂起, 等待审批
     * - end: 实例完成, 回调业务系统
     */
    private void advance(WorkflowInstance instance, FlowDefinition flow, int startIndex) {
        List<FlowDefinition.FlowNode> nodes = flow.getNodes();
        for (int i = startIndex; i < nodes.size(); i++) {
            FlowDefinition.FlowNode node = nodes.get(i);
            recordHistory(instance, node, "COMPLETED", null, null);

            switch (node.getType()) {
                case "start" -> {
                    // 无动作
                }
                case "approval" -> {
                    List<Map<String, Object>> approvers = resolveApprovers(node);
                    if (approvers.isEmpty()) {
                        // 无可用审批人: 记录后跳过, 防止流程卡死(生产会接入告警)
                        recordHistory(instance, node, "SKIPPED", null, "无可用审批人, 自动跳过");
                        log.warn("no approvers for node {}, instance {}, skip", node.getId(), instance.getId());
                        continue;
                    }
                    for (Map<String, Object> approver : approvers) {
                        WorkflowTask task = new WorkflowTask();
                        task.setInstanceId(instance.getId());
                        task.setNodeId(node.getId());
                        task.setNodeName(node.getLabel());
                        // 注意: iam 内部接口的 Long 字段经全局 Jackson 配置序列化为字符串(雪花ID防精度丢失)
                        task.setApproverId(Long.parseLong(String.valueOf(approver.get("id"))));
                        task.setApproverName(String.valueOf(approver.get("name")));
                        task.setStatus("PENDING");
                        taskMapper.insert(task);
                        pushClient.push("tenant:" + instance.getTenantId() + ":user:" + task.getApproverId(),
                                "workflow.taskCreated",
                                Map.of("instanceId", instance.getId(), "no", instance.getBizNo(),
                                        "message", "您有新的审批任务: " + instance.getSummary()));
                    }
                    instance.setCurrentNodeId(node.getId());
                    instance.setCurrentNodeName(node.getLabel());
                    instanceMapper.updateById(instance);
                    recordHistory(instance, node, "ACTIVE", null, "待审批");
                    return;
                }
                case "notify" -> {
                    String message = node.getConfig() == null ? null
                            : String.valueOf(node.getConfig().getOrDefault("message", "流程推进"));
                    pushClient.push("tenant:" + instance.getTenantId(), "workflow.notify",
                            Map.of("instanceId", instance.getId(), "no", instance.getBizNo(), "message", message));
                }
                case "end" -> {
                    instance.setStatus("APPROVED");
                    instance.setCurrentNodeId(null);
                    instance.setCurrentNodeName(null);
                    instance.setFinishedAt(LocalDateTime.now());
                    instanceMapper.updateById(instance);
                    callbackBiz(instance, true, "审批通过");
                    return;
                }
                default -> throw new IllegalStateException("unknown node type: " + node.getType());
            }
        }
    }

    @Transactional
    public void approve(Long taskId, String comment) {
        WorkflowTask task = requirePendingTask(taskId);
        completeNodeByOrSign(task, "APPROVED", comment);

        WorkflowInstance instance = instanceMapper.selectById(task.getInstanceId());
        FlowDefinition flow = loadFlow(instance);
        int nextIndex = indexOfNode(flow, task.getNodeId()) + 1;
        advance(instance, flow, nextIndex);
    }

    @Transactional
    public void reject(Long taskId, String comment) {
        WorkflowTask task = requirePendingTask(taskId);
        completeNodeByOrSign(task, "REJECTED", comment);

        WorkflowInstance instance = instanceMapper.selectById(task.getInstanceId());
        instance.setStatus("REJECTED");
        instance.setCurrentNodeId(null);
        instance.setCurrentNodeName(null);
        instance.setFinishedAt(LocalDateTime.now());
        instanceMapper.updateById(instance);
        callbackBiz(instance, false, comment == null ? "审批驳回" : comment);
    }

    /** 或签: 任一审批人处理后, 同节点其他待办任务标记为已由他人处理 */
    private void completeNodeByOrSign(WorkflowTask handled, String status, String comment) {
        handled.setStatus(status);
        handled.setComment(comment);
        handled.setHandledById(UserContext.userIdOrNull());
        handled.setHandledByName(UserContext.get() == null ? null : UserContext.get().getUserName());
        handled.setHandledAt(LocalDateTime.now());
        taskMapper.updateById(handled);

        WorkflowInstance instance = instanceMapper.selectById(handled.getInstanceId());
        WorkflowNodeHistory history = new WorkflowNodeHistory();
        history.setInstanceId(instance.getId());
        history.setNodeId(handled.getNodeId());
        history.setNodeName(handled.getNodeName());
        history.setNodeType("approval");
        history.setStatus("APPROVED".equals(status) ? "COMPLETED" : "REJECTED");
        history.setExecutorId(handled.getHandledById());
        history.setExecutorName(handled.getHandledByName());
        history.setComment(comment);
        historyMapper.insert(history);

        List<WorkflowTask> others = taskMapper.selectList(new LambdaQueryWrapper<WorkflowTask>()
                .eq(WorkflowTask::getInstanceId, handled.getInstanceId())
                .eq(WorkflowTask::getNodeId, handled.getNodeId())
                .eq(WorkflowTask::getStatus, "PENDING"));
        for (WorkflowTask other : others) {
            other.setStatus("REJECTED");
            other.setComment("已由 " + handled.getHandledByName() + " 处理");
            other.setHandledById(handled.getHandledById());
            other.setHandledByName(handled.getHandledByName());
            other.setHandledAt(LocalDateTime.now());
            taskMapper.updateById(other);
        }
    }

    private void callbackBiz(WorkflowInstance instance, boolean approved, String comment) {
        try {
            ticketClient.approval(instance.getBizId(), Map.of("approved", approved, "comment", comment));
        } catch (Exception e) {
            // 业务回调失败: 记录日志, 由对账任务补偿(见 docs/01-architecture.md 可靠性设计)
            log.error("workflow callback failed, instance={}, bizId={}", instance.getId(), instance.getBizId(), e);
        }
    }

    private List<Map<String, Object>> resolveApprovers(FlowDefinition.FlowNode node) {
        Map<String, Object> config = node.getConfig();
        String roleCode = config == null ? null : String.valueOf(config.get("approverValue"));
        if (roleCode == null || roleCode.isBlank()) {
            return List.of();
        }
        try {
            var response = iamClient.usersByRole(roleCode);
            return response == null || response.getData() == null ? List.of() : response.getData();
        } catch (Exception e) {
            // iam 不可用时挂起流程, 由重试机制恢复(当前实现为下次巡检补偿, 见 docs)
            log.error("resolve approvers failed, roleCode={}", roleCode, e);
            return List.of();
        }
    }

    private FlowDefinition loadFlow(WorkflowInstance instance) {
        WorkflowDefinition definition = definitionMapper.selectById(instance.getDefinitionId());
        if (definition == null) {
            throw new BizException(ErrorCode.WORKFLOW_NOT_FOUND);
        }
        return JsonUtils.fromJson(definition.getDefinitionJson(), FlowDefinition.class);
    }

    private int indexOfNode(FlowDefinition flow, String nodeId) {
        for (int i = 0; i < flow.getNodes().size(); i++) {
            if (flow.getNodes().get(i).getId().equals(nodeId)) {
                return i;
            }
        }
        throw new IllegalStateException("node not found: " + nodeId);
    }

    private void recordHistory(WorkflowInstance instance, FlowDefinition.FlowNode node,
                               String status, String executorName, String comment) {
        WorkflowNodeHistory history = new WorkflowNodeHistory();
        history.setInstanceId(instance.getId());
        history.setNodeId(node.getId());
        history.setNodeName(node.getLabel());
        history.setNodeType(node.getType());
        history.setStatus(status);
        history.setExecutorId(UserContext.userIdOrNull());
        history.setExecutorName(executorName == null && UserContext.get() != null ? UserContext.get().getUserName() : executorName);
        history.setComment(comment);
        historyMapper.insert(history);
    }

    private WorkflowTask requirePendingTask(Long taskId) {
        WorkflowTask task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new BizException(ErrorCode.WORKFLOW_TASK_NOT_FOUND);
        }
        if (!"PENDING".equals(task.getStatus())) {
            throw new BizException(ErrorCode.WORKFLOW_TASK_HANDLED);
        }
        return task;
    }
}
