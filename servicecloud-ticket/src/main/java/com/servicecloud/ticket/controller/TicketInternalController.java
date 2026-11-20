package com.servicecloud.ticket.controller;

import com.servicecloud.common.core.PageResult;
import com.servicecloud.common.core.R;
import com.servicecloud.ticket.dto.TicketCreateRequest;
import com.servicecloud.ticket.dto.TicketQuery;
import com.servicecloud.ticket.entity.TicketCategory;
import com.servicecloud.ticket.service.TicketService;
import com.servicecloud.ticket.vo.TicketDetailVO;
import com.servicecloud.ticket.vo.TicketVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 内部接口: 工作流审批回调 / 开放平台与 Agent 服务的数据通道
 * 由 InternalApiInterceptor 校验内部令牌, 租户上下文取请求头 X-Tenant-Id
 */
@RestController
@RequestMapping("/internal/tickets")
@RequiredArgsConstructor
public class TicketInternalController {

    private final TicketService ticketService;

    @GetMapping("/{id}")
    public R<TicketDetailVO> detail(@PathVariable Long id) {
        return R.ok(ticketService.detail(id));
    }

    /** 工作流审批结果回调 */
    @PostMapping("/{id}/approval")
    public R<Void> approval(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        boolean approved = Boolean.TRUE.equals(body.get("approved"));
        String comment = body.get("comment") == null ? null : String.valueOf(body.get("comment"));
        ticketService.onApprovalResult(id, approved, comment);
        return R.ok();
    }

    /** 供开放平台/Agent 查询租户工单 */
    @GetMapping
    public R<PageResult<TicketVO>> page(@RequestParam(required = false) String status,
                                        @RequestParam(required = false) String keyword,
                                        @RequestParam(defaultValue = "1") long page,
                                        @RequestParam(defaultValue = "10") long size) {
        TicketQuery query = new TicketQuery();
        query.setStatus(status);
        query.setKeyword(keyword);
        query.setPage(page);
        query.setSize(size);
        return R.ok(ticketService.page(query));
    }

    /** 供 Agent 创建工单(无登录态, 渠道标记为 API, 创建人记为助手) */
    @PostMapping
    public R<Long> create(@RequestBody TicketCreateRequest request) {
        return R.ok(ticketService.create(request));
    }

    /** 供 Agent 查询工单概况 */
    @GetMapping("/stats")
    public R<Map<String, Object>> stats() {
        return R.ok(ticketService.stats());
    }

    /** 供 Agent 获取工单分类(智能分类建议) */
    @GetMapping("/categories")
    public R<List<TicketCategory>> categories() {
        return R.ok(ticketService.categories());
    }
}
