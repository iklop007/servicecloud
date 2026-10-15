package com.servicecloud.ticket.client;

import com.servicecloud.common.core.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.Map;

/**
 * 工作流服务客户端(P0/P1 工单自动发起审批流)
 * 本地开发直连 url, 生产走 Nacos 服务发现(servicecloud.services.workflow.url 留空)
 */
@FeignClient(name = "servicecloud-workflow", url = "${servicecloud.services.workflow.url:}", contextId = "workflow")
public interface WorkflowClient {

    @PostMapping("/internal/instances/start")
    R<Map<String, Object>> startInstance(@RequestBody Map<String, Object> request);
}
