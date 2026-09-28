package com.servicecloud.iam.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.servicecloud.common.context.UserContext;
import com.servicecloud.common.core.PageResult;
import com.servicecloud.common.core.R;
import com.servicecloud.infra.audit.AuditLogMapper;
import com.servicecloud.infra.audit.AuditLogRecord;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 审计日志查询: 租户用户仅见本租户(多租户拦截器自动过滤),
 * 平台管理员可见全量, 可按租户过滤
 */
@RestController
@RequestMapping("/api/audit")
@RequiredArgsConstructor
public class AuditController {

    private final AuditLogMapper auditLogMapper;

    @GetMapping("/logs")
    public R<PageResult<AuditLogRecord>> page(@RequestParam(required = false) Long tenantId,
                                              @RequestParam(required = false) String action,
                                              @RequestParam(defaultValue = "1") long page,
                                              @RequestParam(defaultValue = "10") long size) {
        LambdaQueryWrapper<AuditLogRecord> wrapper = new LambdaQueryWrapper<>();
        if (tenantId != null && UserContext.get() != null && UserContext.get().isPlatformAdmin()) {
            wrapper.eq(AuditLogRecord::getTenantId, tenantId);
        }
        if (action != null && !action.isBlank()) {
            wrapper.eq(AuditLogRecord::getAction, action);
        }
        wrapper.orderByDesc(AuditLogRecord::getCreatedAt);
        Page<AuditLogRecord> result = auditLogMapper.selectPage(new Page<>(page, size), wrapper);
        return R.ok(PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), result.getRecords()));
    }
}
