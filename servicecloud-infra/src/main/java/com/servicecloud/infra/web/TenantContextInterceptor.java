package com.servicecloud.infra.web;

import com.servicecloud.common.context.Constants;
import com.servicecloud.common.context.TenantContext;
import com.servicecloud.common.context.UserContext;
import com.servicecloud.common.security.LoginUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 租户上下文解析:
 * 1. 普通租户用户: 强制使用 JWT 中的 tenantId, 请求头里的 X-Tenant-Id 一律忽略(防越权)
 * 2. 平台管理员: 默认平台视角(全量), 可携带 X-Tenant-Id 切换租户视角
 * 3. 内部调用(无登录态): 信任 X-Tenant-Id(入口已由 InternalApiInterceptor 校验令牌)
 */
@Component
public class TenantContextInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        LoginUser user = UserContext.get();
        String headerTenant = request.getHeader(Constants.HEADER_TENANT_ID);

        if (user == null) {
            // 内部调用 / 白名单接口: 仅信任请求头
            if (headerTenant != null && !headerTenant.isBlank()) {
                TenantContext.set(parse(headerTenant), null);
            }
            return true;
        }

        if (user.isPlatformAdmin()) {
            // 平台管理员: 默认不设置上下文(null = 全量视角, 拦截器跳过注入);
            // 携带 X-Tenant-Id 时切换为租户视角
            if (headerTenant != null && !headerTenant.isBlank()) {
                TenantContext.set(parse(headerTenant), null);
            }
        } else {
            TenantContext.set(user.getTenantId(), null);
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        TenantContext.clear();
    }

    private Long parse(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
