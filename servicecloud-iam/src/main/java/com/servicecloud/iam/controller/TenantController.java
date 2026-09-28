package com.servicecloud.iam.controller;

import com.servicecloud.common.context.UserContext;
import com.servicecloud.common.core.BizException;
import com.servicecloud.common.core.ErrorCode;
import com.servicecloud.common.core.PageResult;
import com.servicecloud.common.core.R;
import com.servicecloud.iam.dto.TenantRequest;
import com.servicecloud.iam.service.TenantService;
import com.servicecloud.iam.vo.TenantVO;
import com.servicecloud.infra.audit.AuditLogAspect.AuditLog;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/tenants")
@RequiredArgsConstructor
public class TenantController {

    private final TenantService tenantService;

    @GetMapping
    public R<PageResult<TenantVO>> page(@RequestParam(required = false) String keyword,
                                        @RequestParam(defaultValue = "1") long page,
                                        @RequestParam(defaultValue = "10") long size) {
        assertPlatformAdmin();
        return R.ok(tenantService.page(keyword, page, size));
    }

    @GetMapping("/current")
    public R<TenantVO> current() {
        return R.ok(tenantService.current());
    }

    @PostMapping
    @AuditLog(action = "CREATE_TENANT", description = "开通租户")
    public R<Long> create(@Valid @RequestBody TenantRequest request) {
        assertPlatformAdmin();
        return R.ok(tenantService.create(request));
    }

    @PutMapping("/{id}/status")
    @AuditLog(action = "UPDATE_TENANT_STATUS", description = "变更租户状态")
    public R<Void> updateStatus(@PathVariable Long id, @RequestBody Map<String, Integer> body) {
        assertPlatformAdmin();
        tenantService.updateStatus(id, body.get("status"));
        return R.ok();
    }

    @PutMapping("/{id}")
    @AuditLog(action = "UPDATE_TENANT", description = "更新租户信息")
    public R<Void> update(@PathVariable Long id, @Valid @RequestBody TenantRequest request) {
        assertPlatformAdmin();
        tenantService.update(id, request);
        return R.ok();
    }

    private void assertPlatformAdmin() {
        if (UserContext.get() == null || !UserContext.get().isPlatformAdmin()) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅平台管理员可操作");
        }
    }
}
