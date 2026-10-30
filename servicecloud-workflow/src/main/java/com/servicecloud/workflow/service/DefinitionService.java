package com.servicecloud.workflow.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.servicecloud.common.core.BizException;
import com.servicecloud.common.core.ErrorCode;
import com.servicecloud.common.util.JsonUtils;
import com.servicecloud.workflow.dsl.FlowDefinition;
import com.servicecloud.workflow.dsl.FlowValidator;
import com.servicecloud.workflow.entity.WorkflowDefinition;
import com.servicecloud.workflow.mapper.WorkflowDefinitionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 流程定义管理: 创建(草稿)、编辑、发布、停用
 * 一期不支持在线修改已发布版本, 变更需走"停用→编辑→重新发布"流程, 保证运行中实例的流程快照稳定
 */
@Service
@RequiredArgsConstructor
public class DefinitionService {

    private final WorkflowDefinitionMapper definitionMapper;

    public List<WorkflowDefinition> list() {
        return definitionMapper.selectList(new LambdaQueryWrapper<WorkflowDefinition>()
                .orderByDesc(WorkflowDefinition::getUpdatedAt));
    }

    public WorkflowDefinition get(Long id) {
        WorkflowDefinition definition = definitionMapper.selectById(id);
        if (definition == null) {
            throw new BizException(ErrorCode.WORKFLOW_NOT_FOUND);
        }
        return definition;
    }

    public Long create(String code, String name, String description, String definitionJson) {
        FlowDefinition flow = parseAndValidate(definitionJson);
        if (definitionMapper.selectCount(new LambdaQueryWrapper<WorkflowDefinition>()
                .eq(WorkflowDefinition::getCode, code)) > 0) {
            throw new BizException(ErrorCode.CONFLICT, "流程编码已存在: " + code);
        }
        WorkflowDefinition definition = new WorkflowDefinition();
        definition.setCode(code);
        definition.setName(name == null || name.isBlank() ? flow.getName() : name);
        definition.setDescription(description == null ? flow.getDescription() : description);
        definition.setVersion(1);
        definition.setStatus("DRAFT");
        definition.setDefinitionJson(definitionJson);
        definitionMapper.insert(definition);
        return definition.getId();
    }

    public void update(Long id, String name, String description, String definitionJson) {
        WorkflowDefinition definition = requireDraft(id);
        FlowDefinition flow = parseAndValidate(definitionJson);
        if (name != null && !name.isBlank()) {
            definition.setName(name);
        }
        definition.setDescription(description == null ? flow.getDescription() : description);
        definition.setDefinitionJson(definitionJson);
        definitionMapper.updateById(definition);
    }

    public void publish(Long id) {
        WorkflowDefinition definition = requireDraft(id);
        definition.setStatus("PUBLISHED");
        definition.setPublishedAt(LocalDateTime.now());
        definitionMapper.updateById(definition);
    }

    public void disable(Long id) {
        WorkflowDefinition definition = definitionMapper.selectById(id);
        if (definition == null) {
            throw new BizException(ErrorCode.WORKFLOW_NOT_FOUND);
        }
        definition.setStatus("DRAFT");
        definitionMapper.updateById(definition);
    }

    public void remove(Long id) {
        WorkflowDefinition definition = definitionMapper.selectById(id);
        if (definition == null) {
            throw new BizException(ErrorCode.WORKFLOW_NOT_FOUND);
        }
        if ("PUBLISHED".equals(definition.getStatus())) {
            throw new BizException(ErrorCode.CONFLICT, "已发布流程不能删除, 请先停用");
        }
        definitionMapper.deleteById(id);
    }

    private FlowDefinition parseAndValidate(String definitionJson) {
        FlowDefinition flow;
        try {
            flow = JsonUtils.fromJson(definitionJson, FlowDefinition.class);
        } catch (Exception e) {
            throw new BizException(ErrorCode.WORKFLOW_DEF_INVALID, "流程定义 JSON 解析失败: " + e.getMessage());
        }
        FlowValidator.validate(flow);
        return flow;
    }

    private WorkflowDefinition requireDraft(Long id) {
        WorkflowDefinition definition = definitionMapper.selectById(id);
        if (definition == null) {
            throw new BizException(ErrorCode.WORKFLOW_NOT_FOUND);
        }
        if (!"DRAFT".equals(definition.getStatus())) {
            throw new BizException(ErrorCode.CONFLICT, "仅草稿状态可编辑/发布");
        }
        return definition;
    }
}
