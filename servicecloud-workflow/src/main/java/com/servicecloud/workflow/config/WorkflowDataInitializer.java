package com.servicecloud.workflow.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.servicecloud.infra.tenant.TenantCodeResolver;
import com.servicecloud.workflow.entity.WorkflowDefinition;
import com.servicecloud.workflow.mapper.WorkflowDefinitionMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 演示环境种子数据(幂等): 为演示租户初始化"高优先级工单审批流"并发布
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WorkflowDataInitializer implements ApplicationRunner {

    private static final String APPROVAL_FLOW_JSON = """
            {
              "name": "高优先级工单审批流",
              "description": "P0/P1 工单强制主管审批, 审批通过后通知坐席处理",
              "nodes": [
                {"id": "n1", "type": "start", "label": "开始"},
                {"id": "n2", "type": "approval", "label": "主管审批",
                 "config": {"approverType": "ROLE", "approverValue": "MANAGER"}},
                {"id": "n3", "type": "notify", "label": "通知坐席",
                 "config": {"message": "高优工单审批通过, 请及时接单处理"}},
                {"id": "n4", "type": "end", "label": "结束"}
              ]
            }
            """;

    private final WorkflowDefinitionMapper definitionMapper;
    private final TenantCodeResolver tenantCodeResolver;

    @Override
    public void run(ApplicationArguments args) {
        Long nebulaId = tenantCodeResolver.tenantIdByCode("nebula");
        Long yunqiId = tenantCodeResolver.tenantIdByCode("yunqi");
        if (nebulaId == null) {
            log.warn("demo tenant not ready, skip workflow seed");
            return;
        }
        ensureDefinition(nebulaId);
        if (yunqiId != null) {
            ensureDefinition(yunqiId);
        }
    }

    private void ensureDefinition(Long tenantId) {
        if (definitionMapper.selectCount(new LambdaQueryWrapper<WorkflowDefinition>()
                .eq(WorkflowDefinition::getTenantId, tenantId)
                .eq(WorkflowDefinition::getCode, "ticket_priority_approval")) > 0) {
            return;
        }
        WorkflowDefinition definition = new WorkflowDefinition();
        definition.setTenantId(tenantId);
        definition.setCode("ticket_priority_approval");
        definition.setName("高优先级工单审批流");
        definition.setVersion(1);
        definition.setStatus("PUBLISHED");
        definition.setDescription("P0/P1 工单强制主管审批");
        definition.setDefinitionJson(APPROVAL_FLOW_JSON);
        definition.setPublishedAt(LocalDateTime.now());
        definitionMapper.insert(definition);
        log.info("workflow seed for tenant {}", tenantId);
    }
}
