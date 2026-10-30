package com.servicecloud.workflow.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.servicecloud.common.context.UserContext;
import com.servicecloud.common.core.R;
import com.servicecloud.infra.audit.AuditLogAspect.AuditLog;
import com.servicecloud.workflow.entity.WorkflowDefinition;
import com.servicecloud.workflow.entity.WorkflowInstance;
import com.servicecloud.workflow.entity.WorkflowNodeHistory;
import com.servicecloud.workflow.entity.WorkflowTask;
import com.servicecloud.workflow.mapper.WorkflowInstanceMapper;
import com.servicecloud.workflow.mapper.WorkflowNodeHistoryMapper;
import com.servicecloud.workflow.mapper.WorkflowTaskMapper;
import com.servicecloud.workflow.service.DefinitionService;
import com.servicecloud.workflow.service.WorkflowEngine;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/workflow")
@RequiredArgsConstructor
public class WorkflowController {

    private final DefinitionService definitionService;
    private final WorkflowEngine workflowEngine;
    private final WorkflowInstanceMapper instanceMapper;
    private final WorkflowTaskMapper taskMapper;
    private final WorkflowNodeHistoryMapper historyMapper;

    // ---------- 流程定义 ----------

    @GetMapping("/definitions")
    public R<List<WorkflowDefinition>> definitions() {
        return R.ok(definitionService.list());
    }

    @GetMapping("/definitions/{id}")
    public R<WorkflowDefinition> definition(@PathVariable Long id) {
        return R.ok(definitionService.get(id));
    }

    @PostMapping("/definitions")
    @AuditLog(action = "CREATE_WORKFLOW", description = "创建流程定义")
    public R<Long> createDefinition(@RequestBody Map<String, String> body) {
        return R.ok(definitionService.create(body.get("code"), body.get("name"),
                body.get("description"), body.get("definitionJson")));
    }

    @PutMapping("/definitions/{id}")
    @AuditLog(action = "UPDATE_WORKFLOW", description = "编辑流程定义")
    public R<Void> updateDefinition(@PathVariable Long id, @RequestBody Map<String, String> body) {
        definitionService.update(id, body.get("name"), body.get("description"), body.get("definitionJson"));
        return R.ok();
    }

    @PostMapping("/definitions/{id}/publish")
    @AuditLog(action = "PUBLISH_WORKFLOW", description = "发布流程")
    public R<Void> publish(@PathVariable Long id) {
        definitionService.publish(id);
        return R.ok();
    }

    @PostMapping("/definitions/{id}/disable")
    @AuditLog(action = "DISABLE_WORKFLOW", description = "停用流程")
    public R<Void> disable(@PathVariable Long id) {
        definitionService.disable(id);
        return R.ok();
    }

    @DeleteMapping("/definitions/{id}")
    @AuditLog(action = "DELETE_WORKFLOW", description = "删除流程定义")
    public R<Void> deleteDefinition(@PathVariable Long id) {
        definitionService.remove(id);
        return R.ok();
    }

    // ---------- 流程实例 ----------

    @GetMapping("/instances")
    public R<List<WorkflowInstance>> instances(@RequestParam(name = "ticketId", required = false) Long ticketId) {
        LambdaQueryWrapper<WorkflowInstance> wrapper = new LambdaQueryWrapper<WorkflowInstance>()
                .eq(ticketId != null, WorkflowInstance::getBizId, ticketId)
                .orderByDesc(WorkflowInstance::getCreatedAt);
        return R.ok(instanceMapper.selectList(wrapper));
    }

    @GetMapping("/instances/{id}")
    public R<Map<String, Object>> instanceDetail(@PathVariable Long id) {
        WorkflowInstance instance = instanceMapper.selectById(id);
        List<WorkflowNodeHistory> histories = historyMapper.selectList(
                new LambdaQueryWrapper<WorkflowNodeHistory>()
                        .eq(WorkflowNodeHistory::getInstanceId, id)
                        .orderByAsc(WorkflowNodeHistory::getCreatedAt));
        List<WorkflowTask> tasks = taskMapper.selectList(
                new LambdaQueryWrapper<WorkflowTask>()
                        .eq(WorkflowTask::getInstanceId, id)
                        .orderByAsc(WorkflowTask::getCreatedAt));
        Map<String, Object> detail = new HashMap<>();
        detail.put("instance", instance);
        detail.put("histories", histories);
        detail.put("tasks", tasks);
        return R.ok(detail);
    }

    // ---------- 审批任务 ----------

    @GetMapping("/tasks/my")
    public R<List<WorkflowTask>> myTasks() {
        return R.ok(taskMapper.selectList(new LambdaQueryWrapper<WorkflowTask>()
                .eq(WorkflowTask::getApproverId, UserContext.get().getUserId())
                .eq(WorkflowTask::getStatus, "PENDING")
                .orderByDesc(WorkflowTask::getCreatedAt)));
    }

    @PostMapping("/tasks/{id}/approve")
    @AuditLog(action = "APPROVE_TASK", description = "审批通过")
    public R<Void> approve(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body) {
        workflowEngine.approve(id, body == null ? null : body.get("comment"));
        return R.ok();
    }

    @PostMapping("/tasks/{id}/reject")
    @AuditLog(action = "REJECT_TASK", description = "审批驳回")
    public R<Void> reject(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body) {
        workflowEngine.reject(id, body == null ? null : body.get("comment"));
        return R.ok();
    }
}
