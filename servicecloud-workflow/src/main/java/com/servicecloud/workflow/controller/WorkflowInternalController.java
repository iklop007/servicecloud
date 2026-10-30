package com.servicecloud.workflow.controller;

import com.servicecloud.common.core.R;
import com.servicecloud.workflow.service.WorkflowEngine;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 内部接口: 业务服务(工单)发起审批流程, InternalApiInterceptor 鉴权
 */
@RestController
@RequestMapping("/internal/instances")
@RequiredArgsConstructor
public class WorkflowInternalController {

    private final WorkflowEngine workflowEngine;

    @PostMapping("/start")
    public R<Map<String, Object>> start(@RequestBody Map<String, Object> request) {
        String bizType = String.valueOf(request.get("bizType"));
        // 调用方经全局 Jackson 配置(雪花ID防精度丢失)将 Long 序列化为字符串
        Long bizId = Long.parseLong(String.valueOf(request.get("bizId")));
        String bizNo = request.get("bizNo") == null ? null : String.valueOf(request.get("bizNo"));
        String summary = request.get("summary") == null ? null : String.valueOf(request.get("summary"));
        Long instanceId = workflowEngine.startInstance(bizType, bizId, bizNo, summary);
        return R.ok(Map.of("instanceId", instanceId));
    }
}
