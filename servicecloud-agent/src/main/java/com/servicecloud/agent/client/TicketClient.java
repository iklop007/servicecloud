package com.servicecloud.agent.client;

import com.servicecloud.agent.vo.AgentTicketVO;
import com.servicecloud.common.core.PageResult;
import com.servicecloud.common.core.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Map;

/**
 * 工单服务内部接口客户端: Agent 工具的数据通道
 * 租户上下文经 X-Tenant-Id 透传(TraceIdRequestInterceptor), 内部令牌由 InternalTokenRequestInterceptor 附加
 */
@FeignClient(name = "servicecloud-ticket", url = "${servicecloud.services.ticket.url:}", contextId = "ticket")
public interface TicketClient {

    @GetMapping("/internal/tickets")
    R<PageResult<AgentTicketVO>> page(@RequestParam("status") String status,
                                      @RequestParam("keyword") String keyword,
                                      @RequestParam("page") long page,
                                      @RequestParam("size") long size);

    @PostMapping("/internal/tickets")
    R<Long> create(@RequestBody Map<String, Object> body);

    @GetMapping("/internal/tickets/stats")
    R<Map<String, Object>> stats();

    @GetMapping("/internal/categories")
    R<List<Map<String, Object>>> categories();
}
