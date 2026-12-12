package com.servicecloud.ticket.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.servicecloud.common.context.Constants;
import com.servicecloud.common.context.TenantContext;
import com.servicecloud.common.context.UserContext;
import com.servicecloud.common.core.BizException;
import com.servicecloud.common.core.ErrorCode;
import com.servicecloud.common.core.PageResult;
import com.servicecloud.infra.cache.CacheService;
import com.servicecloud.infra.event.DomainEvent;
import com.servicecloud.infra.event.EventPublisher;
import com.servicecloud.infra.push.PushGatewayClient;
import com.servicecloud.ticket.client.WorkflowClient;
import com.servicecloud.ticket.dto.CommentRequest;
import com.servicecloud.ticket.dto.TicketActionRequest;
import com.servicecloud.ticket.dto.TicketCreateRequest;
import com.servicecloud.ticket.dto.TicketQuery;
import com.servicecloud.ticket.entity.Ticket;
import com.servicecloud.ticket.entity.TicketCategory;
import com.servicecloud.ticket.entity.TicketComment;
import com.servicecloud.ticket.entity.TicketLog;
import com.servicecloud.ticket.enums.TicketStatus;
import com.servicecloud.ticket.mapper.TicketCategoryMapper;
import com.servicecloud.ticket.mapper.TicketCommentMapper;
import com.servicecloud.ticket.mapper.TicketLogMapper;
import com.servicecloud.ticket.mapper.TicketMapper;
import com.servicecloud.ticket.vo.TicketDetailVO;
import com.servicecloud.ticket.vo.TicketVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class TicketService {

    /** SLA 时限(分钟): 按优先级 [响应时限, 解决时限] */
    private static final Map<Integer, int[]> SLA_RULES = Map.of(
            0, new int[]{15, 240},
            1, new int[]{30, 480},
            2, new int[]{120, 1440},
            3, new int[]{480, 4320}
    );

    private final TicketMapper ticketMapper;
    private final TicketCategoryMapper categoryMapper;
    private final TicketCommentMapper commentMapper;
    private final TicketLogMapper logMapper;
    private final TicketSearchService searchService;
    private final CacheService cacheService;
    private final EventPublisher eventPublisher;
    private final PushGatewayClient pushClient;
    private final WorkflowClient workflowClient;
    private final HotKeyLocalCache hotKeyLocalCache;

    public PageResult<TicketVO> page(TicketQuery query) {
        return searchService.search(query);
    }

    public TicketDetailVO detail(Long id) {
        // 读穿缓存 + singleflight 防击穿: 详情接口是列表点击后的高频接口
        return cacheService.getOrLoad("ticket:detail:" + id, TicketDetailVO.class,
                Duration.ofSeconds(60), () -> loadDetail(id), Duration.ofSeconds(10));
    }

    @Transactional
    public Long create(TicketCreateRequest request) {
        Long tenantId = TenantContext.tenantId();
        if (tenantId == null) {
            throw new BizException(ErrorCode.FORBIDDEN, "缺少租户上下文");
        }

        TicketCategory category = resolveCategory(request.getCategoryId(), tenantId);
        int priority = request.getPriority() != null ? request.getPriority() : category.getDefaultPriority();
        LocalDateTime now = LocalDateTime.now();
        int[] sla = SLA_RULES.getOrDefault(priority, SLA_RULES.get(3));

        Ticket ticket = new Ticket();
        ticket.setNo(nextTicketNo());
        ticket.setTitle(request.getTitle());
        ticket.setDescription(request.getDescription());
        ticket.setCategoryId(category.getId());
        ticket.setCategoryName(category.getName());
        ticket.setPriority(priority);
        ticket.setStatus(TicketStatus.PENDING.name());
        ticket.setSlaBreached(0);
        ticket.setRespondDueAt(now.plusMinutes(sla[0]));
        ticket.setResolveDueAt(now.plusMinutes(sla[1]));
        ticket.setCreatorId(UserContext.userIdOrNull());
        ticket.setCreatorName(UserContext.get() == null ? "系统" : UserContext.get().getUserName());
        // 开放平台/Agent 创建的工单标记来源, 便于统计渠道
        ticket.setChannel(UserContext.get() == null ? "API" : "WEB");
        // 多租户拦截器仅在 SQL 层注入 tenant_id, 不会回填实体,
        // 后续逻辑(push/事件)依赖实体字段, 这里显式回填
        ticket.setTenantId(tenantId);
        ticketMapper.insert(ticket);

        saveLog(ticket, "CREATE", null, TicketStatus.PENDING.name(), "工单创建");

        // P0/P1 工单强制走审批流, 防止高优工单绕过监管直接处理
        if (priority <= 1) {
            submitApproval(ticket);
        }

        eventPublisher.publishAfterCommit(new DomainEvent(
                Constants.EVENT_TOPIC_TICKET, "ticket.created", String.valueOf(ticket.getId()),
                tenantId, ticket, now));
        notifyTenant(ticket, "ticket.created", "新工单 " + ticket.getNo() + ": " + ticket.getTitle());
        return ticket.getId();
    }

    @Transactional
    public void assign(Long id, TicketActionRequest request) {
        Ticket ticket = requireTicket(id);
        requireTransition(ticket, "ASSIGN");
        ticket.setAssigneeId(request.getAssigneeId());
        ticket.setAssigneeName(request.getAssigneeName());
        if (ticket.getRespondedAt() == null) {
            ticket.setRespondedAt(LocalDateTime.now());
        }
        transition(ticket, "ASSIGN", "指派给 " + request.getAssigneeName());
        notifyUser(ticket, request.getAssigneeId(), "ticket.assigned", "工单 " + ticket.getNo() + " 已指派给您");
    }

    @Transactional
    public void resolve(Long id, TicketActionRequest request) {
        Ticket ticket = requireTicket(id);
        requireTransition(ticket, "RESOLVE");
        ticket.setResolvedAt(LocalDateTime.now());
        transition(ticket, "RESOLVE", request.getRemark());
    }

    @Transactional
    public void close(Long id, TicketActionRequest request) {
        Ticket ticket = requireTicket(id);
        requireTransition(ticket, "CLOSE");
        transition(ticket, "CLOSE", request.getRemark());
    }

    @Transactional
    public void reopen(Long id, TicketActionRequest request) {
        Ticket ticket = requireTicket(id);
        requireTransition(ticket, "REOPEN");
        ticket.setResolvedAt(null);
        ticket.setSlaBreached(0);
        ticket.setResolveDueAt(LocalDateTime.now().plusMinutes(
                SLA_RULES.getOrDefault(ticket.getPriority(), SLA_RULES.get(3))[1]));
        transition(ticket, "REOPEN", request.getRemark());
    }

    /**
     * 审批回调(工作流服务内部调用): 审批通过转处理中, 驳回退回待接单
     */
    @Transactional
    public void onApprovalResult(Long id, boolean approved, String comment) {
        Ticket ticket = requireTicket(id);
        String action = approved ? "APPROVE" : "REJECT";
        requireTransition(ticket, action);
        transition(ticket, action, comment == null ? (approved ? "审批通过" : "审批驳回") : comment);
        if (approved) {
            // 审批通过后自动指派给发起人所在组的待派池, 由主管手动指派(见运营规范)
            notifyTenant(ticket, "ticket.approved", "工单 " + ticket.getNo() + " 审批通过, 待指派处理");
        }
    }

    @Transactional
    public Long comment(Long id, CommentRequest request) {
        Ticket ticket = requireTicket(id);
        TicketComment comment = new TicketComment();
        comment.setTicketId(id);
        comment.setUserId(UserContext.userIdOrNull());
        comment.setUserName(UserContext.get() == null ? "系统" : UserContext.get().getUserName());
        comment.setContent(request.getContent());
        commentMapper.insert(comment);
        notifyTenant(ticket, "ticket.commented", "工单 " + ticket.getNo() + " 有新评论");
        return comment.getId();
    }

    /** 列表数据(评论数附加), 供列表页展示 */
    public Map<String, Object> stats() {
        Map<String, Object> stats = new HashMap<>();
        long total = 0;
        long breached = 0;
        long pending = 0;
        Map<String, Long> byStatus = new HashMap<>();
        for (Map<String, Object> row : ticketMapper.countByStatus()) {
            long count = ((Number) row.get("total")).longValue();
            byStatus.put(String.valueOf(row.get("status")), count);
            total += count;
        }
        for (Ticket t : ticketMapper.selectList(new LambdaQueryWrapper<Ticket>()
                .eq(Ticket::getSlaBreached, 1)
                .in(Ticket::getStatus, "PENDING", "APPROVING", "PROCESSING"))) {
            breached++;
        }
        for (Ticket t : ticketMapper.selectList(new LambdaQueryWrapper<Ticket>()
                .eq(Ticket::getStatus, "PENDING"))) {
            pending++;
        }
        stats.put("total", total);
        stats.put("breached", breached);
        stats.put("pending", pending);
        stats.put("byStatus", byStatus);
        return stats;
    }

    public List<Map<String, Object>> trend(int days) {
        return ticketMapper.trendByDay(days);
    }

    public List<TicketCategory> categories() {
        Long tenantId = TenantContext.tenantId();
        if (tenantId == null) {
            throw new BizException(ErrorCode.FORBIDDEN, "缺少租户上下文");
        }
        // 分类列表是高频只读数据(新建工单表单/列表筛选), 走热Key前置缓存:
        // 高频时命中 JVM 本地(1s TTL), 低频时走 Redis 读穿
        return hotKeyLocalCache.getOrLoad("ticket:cate:hot", "ticket:cate:list:" + tenantId,
                List.class, Duration.ofMinutes(5),
                () -> categoryMapper.selectList(new LambdaQueryWrapper<TicketCategory>()
                        .orderByAsc(TicketCategory::getSort)));
    }

    // ---------------- 内部方法 ----------------

    private TicketDetailVO loadDetail(Long id) {
        Ticket ticket = requireTicket(id);
        TicketDetailVO vo = new TicketDetailVO();
        TicketVO base = TicketConverter.toVO(ticket);
        vo.setId(base.getId());
        vo.setNo(base.getNo());
        vo.setTitle(base.getTitle());
        vo.setDescription(base.getDescription());
        vo.setCategoryId(base.getCategoryId());
        vo.setCategoryName(base.getCategoryName());
        vo.setPriority(base.getPriority());
        vo.setStatus(base.getStatus());
        vo.setSlaBreached(base.getSlaBreached());
        vo.setRespondDueAt(base.getRespondDueAt());
        vo.setResolveDueAt(base.getResolveDueAt());
        vo.setRespondedAt(base.getRespondedAt());
        vo.setResolvedAt(base.getResolvedAt());
        vo.setAssigneeId(base.getAssigneeId());
        vo.setAssigneeName(base.getAssigneeName());
        vo.setCreatorId(base.getCreatorId());
        vo.setCreatorName(base.getCreatorName());
        vo.setChannel(base.getChannel());
        vo.setCreatedAt(base.getCreatedAt());

        List<TicketLog> logs = logMapper.selectList(new LambdaQueryWrapper<TicketLog>()
                .eq(TicketLog::getTicketId, id).orderByDesc(TicketLog::getCreatedAt));
        List<TicketComment> comments = commentMapper.selectList(new LambdaQueryWrapper<TicketComment>()
                .eq(TicketComment::getTicketId, id).orderByAsc(TicketComment::getCreatedAt));
        vo.setLogs(logs);
        vo.setComments(comments);
        vo.setCommentCount((long) comments.size());
        vo.setAvailableActions(TicketStatus.actionsOf(TicketStatus.valueOf(ticket.getStatus())));
        return vo;
    }

    private Ticket requireTicket(Long id) {
        Ticket ticket = ticketMapper.selectById(id);
        if (ticket == null) {
            throw new BizException(ErrorCode.TICKET_NOT_FOUND);
        }
        return ticket;
    }

    private void requireTransition(Ticket ticket, String action) {
        TicketStatus current = TicketStatus.valueOf(ticket.getStatus());
        if (current.next(action) == null) {
            throw new BizException(ErrorCode.TICKET_STATE_FORBIDDEN,
                    "工单当前状态(" + current + ")不允许 " + action);
        }
    }

    private void transition(Ticket ticket, String action, String content) {
        String from = ticket.getStatus();
        String to = TicketStatus.valueOf(from).next(action).name();
        ticket.setStatus(to);
        ticketMapper.updateById(ticket);
        saveLog(ticket, action, from, to, content);

        // 状态变更: 失效详情缓存 + 异步索引 + 事件通知
        cacheService.delete("ticket:detail:" + ticket.getId());
        searchService.index(ticket);
        eventPublisher.publishAfterCommit(new DomainEvent(
                Constants.EVENT_TOPIC_TICKET, "ticket." + action.toLowerCase(), String.valueOf(ticket.getId()),
                ticket.getTenantId(), ticket, LocalDateTime.now()));
        notifyTenant(ticket, "ticket." + action.toLowerCase(), "工单 " + ticket.getNo() + " 状态更新: " + from + " → " + to);
    }

    private void saveLog(Ticket ticket, String action, String from, String to, String content) {
        TicketLog log = new TicketLog();
        log.setTicketId(ticket.getId());
        log.setAction(action);
        log.setFromStatus(from);
        log.setToStatus(to);
        log.setOperatorId(UserContext.userIdOrNull());
        log.setOperatorName(UserContext.get() == null ? "系统" : UserContext.get().getUserName());
        log.setContent(content);
        logMapper.insert(log);
    }

    private TicketCategory resolveCategory(Long categoryId, Long tenantId) {
        if (categoryId != null) {
            TicketCategory category = categoryMapper.selectById(categoryId);
            if (category != null) {
                return category;
            }
            throw new BizException(ErrorCode.TICKET_CATEGORY_NOT_FOUND);
        }
        // 未指定分类: 使用默认分类(不存在则创建), 保证开箱即用
        TicketCategory def = categoryMapper.selectOne(new LambdaQueryWrapper<TicketCategory>()
                .eq(TicketCategory::getName, "其他"));
        if (def != null) {
            return def;
        }
        try {
            def = new TicketCategory();
            def.setName("其他");
            def.setDefaultPriority(3);
            def.setSort(99);
            categoryMapper.insert(def);
            return def;
        } catch (DuplicateKeyException e) {
            // 并发创建兜底, 重新查询
            return categoryMapper.selectOne(new LambdaQueryWrapper<TicketCategory>()
                    .eq(TicketCategory::getName, "其他"));
        }
    }

    private String nextTicketNo() {
        String date = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        long seq = cacheService.increment("ticket:no:" + date, Duration.ofDays(2));
        return "T" + date + "-" + String.format("%04d", seq);
    }

    private void submitApproval(Ticket ticket) {
        try {
            Map<String, Object> request = Map.of(
                    "bizType", "TICKET",
                    "bizId", ticket.getId(),
                    "bizNo", ticket.getNo(),
                    "summary", ticket.getTitle());
            workflowClient.startInstance(request);
            ticket.setStatus(TicketStatus.APPROVING.name());
            ticketMapper.updateById(ticket);
            saveLog(ticket, "SUBMIT", TicketStatus.PENDING.name(), TicketStatus.APPROVING.name(), "提交审批");
        } catch (BizException e) {
            // 未配置审批流程(31001/31002)时跳过审批直接进入待接单, 不阻塞创建
            if (e.getCode() == 31001 || e.getCode() == 31002) {
                log.info("no approval flow defined, skip approval, ticketNo={}", ticket.getNo());
            } else {
                throw e;
            }
        }
    }

    private void notifyTenant(Ticket ticket, String type, String message) {
        pushClient.push("tenant:" + ticket.getTenantId(), type,
                Map.of("ticketId", ticket.getId(), "no", ticket.getNo(), "message", message));
    }

    private void notifyUser(Ticket ticket, Long userId, String type, String message) {
        if (userId == null) {
            return;
        }
        pushClient.push("tenant:" + ticket.getTenantId() + ":user:" + userId, type,
                Map.of("ticketId", ticket.getId(), "no", ticket.getNo(), "message", message));
    }
}
