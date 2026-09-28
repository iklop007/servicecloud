package com.servicecloud.iam.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.servicecloud.common.core.BizException;
import com.servicecloud.common.core.ErrorCode;
import com.servicecloud.common.util.JsonUtils;
import com.servicecloud.iam.entity.SysTenant;
import com.servicecloud.iam.mapper.SysTenantMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 * 套餐配额: 按套餐等级定义资源上限, 租户开通/升级套餐时写入租户行
 * 计费系统的额度扣减走开放平台调用计数(见 open 服务), 此处为用户数等资源配额
 */
@Service
@RequiredArgsConstructor
public class QuotaService {

    private static final Map<String, Map<String, Long>> PLAN_QUOTA = Map.of(
            "FREE", Map.of("maxUsers", 5L, "maxTickets", 200L, "apiQps", 10L),
            "PRO", Map.of("maxUsers", 50L, "maxTickets", 2000L, "apiQps", 50L),
            "ULTIMATE", Map.of("maxUsers", 500L, "maxTickets", 20000L, "apiQps", 200L)
    );

    private final SysTenantMapper tenantMapper;

    public static Map<String, Long> quotaOfPlan(String plan) {
        return PLAN_QUOTA.getOrDefault(plan, PLAN_QUOTA.get("FREE"));
    }

    public Map<String, Long> quotaOfTenant(Long tenantId) {
        SysTenant tenant = tenantMapper.selectById(tenantId);
        if (tenant == null) {
            throw new BizException(ErrorCode.TENANT_NOT_FOUND);
        }
        if (tenant.getQuota() == null || tenant.getQuota().isBlank()) {
            return quotaOfPlan(tenant.getPlan());
        }
        Map<String, Long> quota = JsonUtils.fromJson(tenant.getQuota(), new TypeReference<HashMap<String, Long>>() {
        });
        return quota == null ? quotaOfPlan(tenant.getPlan()) : quota;
    }

    public void checkUserQuota(Long tenantId, long currentUsers) {
        Map<String, Long> quota = quotaOfTenant(tenantId);
        long maxUsers = quota.getOrDefault("maxUsers", Long.MAX_VALUE);
        if (currentUsers >= maxUsers) {
            throw new BizException(ErrorCode.QUOTA_EXCEEDED, "用户数已达套餐上限(" + maxUsers + "), 请升级套餐");
        }
    }
}
