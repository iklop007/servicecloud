package com.servicecloud.infra.tenant;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 租户编码 → ID 解析
 * <p>
 * 一期各服务共享同一物理库, 允许跨域只读 sys_tenant(仅用于初始化与内部校验);
 * 数据库拆分后此依赖将移除, 统一改为调用 iam 内部接口
 */
@Component
@RequiredArgsConstructor
public class TenantCodeResolver {

    private final JdbcTemplate jdbcTemplate;

    public Long tenantIdByCode(String code) {
        var list = jdbcTemplate.queryForList(
                "SELECT id FROM sys_tenant WHERE code = ? AND deleted = 0 LIMIT 1", code);
        return list.isEmpty() ? null : ((Number) list.get(0).get("id")).longValue();
    }
}
