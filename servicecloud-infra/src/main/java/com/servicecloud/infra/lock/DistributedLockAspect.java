package com.servicecloud.infra.lock;

import com.servicecloud.common.context.TenantContext;
import com.servicecloud.common.context.UserContext;
import com.servicecloud.common.core.BizException;
import com.servicecloud.common.core.ErrorCode;
import lombok.RequiredArgsConstructor;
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

/**
 * 声明式分布式锁: 注解 key 支持 SpEL(#参数名 或 #userId 等上下文变量)
 * <p>
 * 使用示例: @DistributedLock(key = "'ticket:assign:' + #ticketId", leaseTime = 10000)
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class DistributedLockAspect {

    // 注意: 这里需要接口 DistributedLock, 而非本类内声明的 @DistributedLock 注解
    private final com.servicecloud.infra.lock.DistributedLock distributedLock;
    private final SpelExpressionParser parser = new SpelExpressionParser();
    private final DefaultParameterNameDiscoverer discoverer = new DefaultParameterNameDiscoverer();

    @Around("@annotation(lockAnno)")
    public Object around(ProceedingJoinPoint pjp, DistributedLock lockAnno) throws Throwable {
        String key = resolveKey(pjp, lockAnno.key());
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("lock key must not be blank");
        }
        boolean locked = distributedLock.tryLock(key, lockAnno.waitTime(), lockAnno.leaseTime());
        if (!locked) {
            throw new BizException(ErrorCode.CONFLICT, "操作冲突，请稍后重试");
        }
        try {
            return pjp.proceed();
        } finally {
            distributedLock.unlock(key);
        }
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
        context.setVariable("userId", UserContext.userIdOrNull());
        context.setVariable("tenantId", TenantContext.tenantId());
        return parser.parseExpression(expression).getValue(context, String.class);
    }

    @Documented
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    public @interface DistributedLock {
        /** 锁 key, 支持 SpEL */
        String key();

        long waitTime() default 3000;

        long leaseTime() default 10000;
    }
}
