package com.servicecloud.common.context;

/**
 * 多租户上下文, 由 TenantContextInterceptor 在请求入口写入:
 * 1. 租户用户: 从 JWT 解析 tenantId
 * 2. 平台管理员: 默认 null(全量视角), 通过 X-Tenant-Id 请求头切换租户视角
 * <p>
 * 注意: 异步线程/线程池中不会自动透传, 需要跨线程时用 TaskDecorator 手动传递(见 PushTaskDecorator)
 */
public final class TenantContext {

    private static final ThreadLocal<Long> TENANT_ID = new ThreadLocal<>();
    private static final ThreadLocal<String> TENANT_CODE = new ThreadLocal<>();

    private TenantContext() {
    }

    public static void set(Long tenantId, String tenantCode) {
        TENANT_ID.set(tenantId);
        TENANT_CODE.set(tenantCode);
    }

    /** 可能为 null(null 表示平台视角) */
    public static Long tenantId() {
        return TENANT_ID.get();
    }

    public static String tenantCode() {
        return TENANT_CODE.get();
    }

    public static void clear() {
        TENANT_ID.remove();
        TENANT_CODE.remove();
    }
}
