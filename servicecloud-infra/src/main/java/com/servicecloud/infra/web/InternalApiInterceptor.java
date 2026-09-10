package com.servicecloud.infra.web;

import com.servicecloud.common.context.Constants;
import com.servicecloud.common.core.BizException;
import com.servicecloud.common.core.ErrorCode;
import com.servicecloud.common.util.SignUtils;
import com.servicecloud.infra.config.InfraProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 内部接口鉴权: /internal/** 仅允许服务间调用, 校验共享内部令牌
 * 内部接口不对外暴露(生产网关层同样拦截 /internal 前缀)
 */
@Component
@RequiredArgsConstructor
public class InternalApiInterceptor implements HandlerInterceptor {

    private final InfraProperties props;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!request.getRequestURI().startsWith("/internal")) {
            return true;
        }
        String token = request.getHeader(Constants.HEADER_INTERNAL_TOKEN);
        if (token == null || !SignUtils.safeEquals(token, props.getSecurity().getInternalToken())) {
            throw new BizException(ErrorCode.FORBIDDEN, "非法内部调用");
        }
        return true;
    }
}
