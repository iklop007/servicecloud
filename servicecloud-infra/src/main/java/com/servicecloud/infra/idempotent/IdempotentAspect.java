package com.servicecloud.infra.idempotent;

import com.servicecloud.common.context.Constants;
import com.servicecloud.common.context.TenantContext;
import com.servicecloud.common.context.UserContext;
import com.servicecloud.common.core.BizException;
import com.servicecloud.common.core.ErrorCode;
import com.servicecloud.infra.cache.CacheService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.time.Duration;

/**
 * 接口幂等: 要求客户端在写操作请求头携带 Idempotency-Key,
 * 通过缓存原子性占位实现"同一请求只生效一次", 网络重试/前端重复提交不会产生脏数据
 * <p>
 * 未携带 Idempotency-Key 的请求直接放行(兼容存量调用方, 由业务侧自行保证幂等)
 */
@Aspect
@Component
@RequiredArgsConstructor
public class IdempotentAspect {

    private final CacheService cacheService;

    @Around("@annotation(idempotent)")
    public Object around(ProceedingJoinPoint pjp, Idempotent idempotent) throws Throwable {
        HttpServletRequest request = currentRequest();
        if (request == null) {
            return pjp.proceed();
        }
        String idemKey = request.getHeader(Constants.HEADER_IDEMPOTENCY_KEY);
        if (idemKey == null || idemKey.isBlank()) {
            return pjp.proceed();
        }
        String cacheKey = "idem:" + UserContext.userIdOrNull() + ":"
                + TenantContext.tenantId() + ":" + request.getRequestURI() + ":" + idemKey;
        if (!cacheService.setIfAbsent(cacheKey, "1", Duration.ofSeconds(idempotent.ttlSeconds()))) {
            throw new BizException(ErrorCode.CONFLICT, "重复请求，请勿重复提交");
        }
        return pjp.proceed();
    }

    private HttpServletRequest currentRequest() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            return attrs.getRequest();
        }
        return null;
    }

    @Documented
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    public @interface Idempotent {
        /** 幂等窗口, 默认 10s */
        int ttlSeconds() default 10;
    }
}
