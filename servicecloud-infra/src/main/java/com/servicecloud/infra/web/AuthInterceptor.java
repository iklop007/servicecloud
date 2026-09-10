package com.servicecloud.infra.web;

import com.servicecloud.common.context.Constants;
import com.servicecloud.common.context.UserContext;
import com.servicecloud.common.core.BizException;
import com.servicecloud.common.core.ErrorCode;
import com.servicecloud.common.security.JwtUtil;
import com.servicecloud.common.security.LoginUser;
import com.servicecloud.infra.config.InfraProperties;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.List;

/**
 * 登录鉴权拦截器: 解析 Bearer Token 写入 UserContext
 * <p>
 * 免登录路径: 基础白名单(actuator/openapi 文档等) + 各服务配置的 servicecloud.security.whitelist
 * 内部接口 /internal/** 不在此鉴权, 由 InternalApiInterceptor 校验内部令牌
 */
@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    private static final List<String> BASE_WHITELIST = List.of(
            "/actuator", "/error", "/v3/api-docs", "/swagger-ui",
            "/api/auth/login", "/internal", "/open"
    );

    private final JwtUtil jwtUtil;
    private final InfraProperties props;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String uri = request.getRequestURI();
        if (isWhitelisted(uri)) {
            return true;
        }
        String auth = request.getHeader("Authorization");
        if (auth == null || !auth.startsWith("Bearer ")) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        try {
            LoginUser user = jwtUtil.parse(auth.substring(7));
            UserContext.set(user);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        UserContext.clear();
    }

    private boolean isWhitelisted(String uri) {
        return BASE_WHITELIST.stream().anyMatch(uri::startsWith)
                || props.getSecurity().getWhitelist().stream().anyMatch(uri::startsWith);
    }
}
