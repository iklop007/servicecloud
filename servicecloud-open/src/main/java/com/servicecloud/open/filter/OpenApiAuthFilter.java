package com.servicecloud.open.filter;

import com.servicecloud.common.context.Constants;
import com.servicecloud.common.context.TenantContext;
import com.servicecloud.common.core.BizException;
import com.servicecloud.common.core.ErrorCode;
import com.servicecloud.common.core.R;
import com.servicecloud.common.util.SignUtils;
import com.servicecloud.infra.cache.CacheService;
import com.servicecloud.open.entity.OpenApp;
import com.servicecloud.open.mapper.OpenAppMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;

import java.io.IOException;
import java.time.Duration;
import java.util.TreeMap;

/**
 * 开放 API 签名鉴权过滤器(/open/v1/**)
 * <p>
 * 签名算法(与 docs/03-openapi-guide.md 保持一致):
 * stringToSign = method + "\n" + path + "\n" + queryString(字典序) + "\n" + bodyMd5 + "\n" + timestamp + "\n" + nonce
 * sign = hex(HMAC-SHA256(appSecret, stringToSign))
 * <p>
 * 防重放: timestamp 5 分钟窗口 + nonce 一次性(Redis setIfAbsent)
 */
@Component
@Order(1)
@RequiredArgsConstructor
public class OpenApiAuthFilter extends OncePerRequestFilter {

    private final OpenAppMapper appMapper;
    private final CacheService cacheService;

    @Value("${servicecloud.open.aes-key}")
    private String aesKey;

    @Value("${servicecloud.open.sign-valid-seconds:300}")
    private long signValidSeconds;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/open/v1");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        try {
            authenticate(request, response, chain);
        } catch (BizException e) {
            // 过滤器内异常不经过 @RestControllerAdvice, 直接按统一格式写响应
            response.setStatus(e.getHttpStatus());
            response.setContentType("application/json;charset=UTF-8");
            R<Void> body = R.fail(e.getCode(), e.getMessage());
            body.setTraceId(MDC.get(Constants.MDC_TRACE_ID));
            response.getWriter().write(com.servicecloud.common.util.JsonUtils.toJson(body));
        }
    }

    private void authenticate(HttpServletRequest request, HttpServletResponse response,
                              FilterChain chain) throws ServletException, IOException {
        String appKey = request.getHeader("X-App-Key");
        String timestamp = request.getHeader("X-Timestamp");
        String nonce = request.getHeader("X-Nonce");
        String sign = request.getHeader("X-Sign");
        if (appKey == null || timestamp == null || nonce == null || sign == null) {
            throw new BizException(ErrorCode.SIGN_INVALID, "缺少签名参数(X-App-Key/X-Timestamp/X-Nonce/X-Sign)");
        }

        // 1. 时间戳窗口校验, 拒绝过期请求
        long ts;
        try {
            ts = Long.parseLong(timestamp);
        } catch (NumberFormatException e) {
            throw new BizException(ErrorCode.SIGN_INVALID, "时间戳格式错误");
        }
        if (Math.abs(System.currentTimeMillis() - ts) > signValidSeconds * 1000) {
            throw new BizException(ErrorCode.SIGN_EXPIRED);
        }

        // 2. 应用有效性校验(不存在与禁用区分错误码, 便于调用方定位)
        OpenApp app = appMapper.selectByAppKey(appKey);
        if (app == null) {
            throw new BizException(ErrorCode.APP_NOT_FOUND);
        }
        if (app.getStatus() == null || app.getStatus() != 1) {
            throw new BizException(ErrorCode.APP_DISABLED);
        }
        String appSecret = com.servicecloud.common.util.AesUtils.decrypt(app.getAppSecret(), aesKey);

        // 3. 签名校验
        ContentCachingRequestWrapper wrapper = new ContentCachingRequestWrapper(request);
        String expected = buildSign(wrapper, appSecret, timestamp, nonce);
        if (!SignUtils.safeEquals(sign, expected)) {
            throw new BizException(ErrorCode.SIGN_INVALID);
        }

        // 4. nonce 防重放: 同一 nonce 全局只允许一次(签名窗口内)
        if (!cacheService.setIfAbsent("open:nonce:" + appKey + ":" + nonce, "1",
                Duration.ofSeconds(signValidSeconds))) {
            throw new BizException(ErrorCode.REPLAY_REJECTED);
        }

        // 5. 建立租户上下文(应用归属租户), 后续查询由多租户拦截器隔离
        TenantContext.set(app.getTenantId(), null);
        request.setAttribute("openApp", app);
        chain.doFilter(wrapper, response);
    }

    private String buildSign(HttpServletRequest request, String secret, String timestamp, String nonce)
            throws IOException {
        String method = request.getMethod();
        String path = request.getRequestURI();
        // 查询参数字典序拼接
        TreeMap<String, String> sorted = new TreeMap<>();
        request.getParameterMap().forEach((k, v) -> sorted.put(k, v == null || v.length == 0 ? "" : v[0]));
        StringBuilder query = new StringBuilder();
        sorted.forEach((k, v) -> {
            if (query.length() > 0) {
                query.append('&');
            }
            query.append(k).append('=').append(v);
        });
        String bodyMd5 = "GET".equals(method) ? "" : SignUtils.sha256Hex(
                new String(request.getInputStream().readAllBytes(), request.getCharacterEncoding() == null
                        ? "UTF-8" : request.getCharacterEncoding()));
        return SignUtils.hmacSha256Hex(secret,
                method + "\n" + path + "\n" + query + "\n" + bodyMd5 + "\n" + timestamp + "\n" + nonce);
    }
}
