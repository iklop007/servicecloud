package com.servicecloud.iam.controller;

import com.servicecloud.common.core.R;
import com.servicecloud.iam.service.QuotaService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 内部接口: 供 open/ticket 等服务查询租户配额, 由 InternalApiInterceptor 鉴权
 */
@RestController
@RequestMapping("/internal/tenants")
@RequiredArgsConstructor
public class TenantInternalController {

    private final QuotaService quotaService;

    @GetMapping("/{tenantId}/quota")
    public R<Map<String, Long>> quota(@PathVariable Long tenantId) {
        return R.ok(quotaService.quotaOfTenant(tenantId));
    }
}
