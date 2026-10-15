package com.servicecloud.ticket.controller;

import com.servicecloud.common.core.PageResult;
import com.servicecloud.common.core.R;
import com.servicecloud.infra.audit.AuditLogAspect.AuditLog;
import com.servicecloud.infra.idempotent.IdempotentAspect.Idempotent;
import com.servicecloud.ticket.dto.CommentRequest;
import com.servicecloud.ticket.dto.TicketActionRequest;
import com.servicecloud.ticket.dto.TicketCreateRequest;
import com.servicecloud.ticket.dto.TicketQuery;
import com.servicecloud.ticket.entity.TicketCategory;
import com.servicecloud.ticket.service.TicketService;
import com.servicecloud.ticket.vo.TicketDetailVO;
import com.servicecloud.ticket.vo.TicketVO;
import jakarta.validation.Valid;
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

@RestController
@RequestMapping("/api/tickets")
@RequiredArgsConstructor
public class TicketController {

    private final TicketService ticketService;

    @GetMapping
    public R<PageResult<TicketVO>> page(@RequestParam(required = false) String keyword,
                                        @RequestParam(required = false) String status,
                                        @RequestParam(required = false) Integer priority,
                                        @RequestParam(required = false) Long categoryId,
                                        @RequestParam(required = false) Long assigneeId,
                                        @RequestParam(required = false) Long creatorId,
                                        @RequestParam(defaultValue = "1") long page,
                                        @RequestParam(defaultValue = "10") long size) {
        TicketQuery query = new TicketQuery();
        query.setKeyword(keyword);
        query.setStatus(status);
        query.setPriority(priority);
        query.setCategoryId(categoryId);
        query.setAssigneeId(assigneeId);
        query.setCreatorId(creatorId);
        query.setPage(page);
        query.setSize(size);
        return R.ok(ticketService.page(query));
    }

    @GetMapping("/{id}")
    public R<TicketDetailVO> detail(@PathVariable Long id) {
        return R.ok(ticketService.detail(id));
    }

    @PostMapping
    @Idempotent(ttlSeconds = 10)
    @AuditLog(action = "CREATE_TICKET", description = "创建工单")
    public R<Long> create(@Valid @RequestBody TicketCreateRequest request) {
        return R.ok(ticketService.create(request));
    }

    @PostMapping("/{id}/assign")
    @AuditLog(action = "ASSIGN_TICKET", description = "指派工单")
    public R<Void> assign(@PathVariable Long id, @RequestBody TicketActionRequest request) {
        ticketService.assign(id, request);
        return R.ok();
    }

    @PostMapping("/{id}/resolve")
    @AuditLog(action = "RESOLVE_TICKET", description = "解决工单")
    public R<Void> resolve(@PathVariable Long id, @RequestBody TicketActionRequest request) {
        ticketService.resolve(id, request);
        return R.ok();
    }

    @PostMapping("/{id}/close")
    @AuditLog(action = "CLOSE_TICKET", description = "关闭工单")
    public R<Void> close(@PathVariable Long id, @RequestBody TicketActionRequest request) {
        ticketService.close(id, request);
        return R.ok();
    }

    @PostMapping("/{id}/reopen")
    @AuditLog(action = "REOPEN_TICKET", description = "重开工单")
    public R<Void> reopen(@PathVariable Long id, @RequestBody TicketActionRequest request) {
        ticketService.reopen(id, request);
        return R.ok();
    }

    @PostMapping("/{id}/comments")
    public R<Long> comment(@PathVariable Long id, @Valid @RequestBody CommentRequest request) {
        return R.ok(ticketService.comment(id, request));
    }

    @GetMapping("/stats")
    public R<Map<String, Object>> stats() {
        return R.ok(ticketService.stats());
    }

    @GetMapping("/trend")
    public R<List<Map<String, Object>>> trend(@RequestParam(defaultValue = "14") int days) {
        return R.ok(ticketService.trend(days));
    }

    @GetMapping("/categories")
    public R<List<TicketCategory>> categories() {
        return R.ok(ticketService.categories());
    }
}
