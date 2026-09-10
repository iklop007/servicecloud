package com.servicecloud.infra.ratelimit;

import com.servicecloud.common.core.BizException;
import com.servicecloud.common.core.ErrorCode;
import com.google.common.util.concurrent.RateLimiter;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.stereotype.Component;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 应用级限流(Guava 令牌桶), key 支持 SpEL
 * <p>
 * 定位: 兜底限流。入口限流在 Go 网关(全局)与 Sentinel(生产, 集群模式),
 * 这里防止网关漏配时单接口被打挂, 阈值按单机容量评估
 */
@Slf4j
@Aspect
@Component
public class RateLimitAspect {

    private final ConcurrentHashMap<String, RateLimiter> limiters = new ConcurrentHashMap<>();
    private final SpelExpressionParser parser = new SpelExpressionParser();
    private final DefaultParameterNameDiscoverer discoverer = new DefaultParameterNameDiscoverer();

    @Around("@annotation(rateLimit)")
    public Object around(ProceedingJoinPoint pjp, RateLimit rateLimit) throws Throwable {
        String key = resolveKey(pjp, rateLimit.key());
        RateLimiter limiter = limiters.computeIfAbsent(key, k -> RateLimiter.create(rateLimit.qps()));
        if (!limiter.tryAcquire(rateLimit.timeoutMs(), java.util.concurrent.TimeUnit.MILLISECONDS)) {
            throw new BizException(ErrorCode.TOO_MANY_REQUESTS);
        }
        return pjp.proceed();
    }

    private String resolveKey(ProceedingJoinPoint pjp, String expression) {
        if (!expression.contains("#")) {
            return expression;
        }
        MethodSignature signature = (MethodSignature) pjp.getSignature();
        String[] paramNames = discoverer.getParameterNames(signature.getMethod());
        StandardEvaluationContext context = new StandardEvaluationContext();
        if (paramNames != null) {
            Object[] args = pjp.getArgs();
            for (int i = 0; i < paramNames.length; i++) {
                context.setVariable(paramNames[i], args[i]);
            }
        }
        return parser.parseExpression(expression).getValue(context, String.class);
    }

    @Documented
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    public @interface RateLimit {
        /** 每秒允许请求数 */
        double qps();

        /** 限流 key, 支持 SpEL, 默认按方法限 */
        String key() default "";

        long timeoutMs() default 500;
    }
}
