package com.servicecloud.workflow.client;

import com.servicecloud.common.core.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.Map;

/**
 * 工单服务客户端: 审批结果回调, 驱动工单状态机流转
 */
@FeignClient(name = "servicecloud-ticket", url = "${servicecloud.services.ticket.url:}", contextId = "ticket")
public interface TicketClient {

    @PostMapping("/internal/tickets/{id}/approval")
    R<Void> approval(@PathVariable("id") Long ticketId, @RequestBody Map<String, Object> body);
}
