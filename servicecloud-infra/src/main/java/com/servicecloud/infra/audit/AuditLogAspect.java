package com.servicecloud.infra.audit;

import com.servicecloud.common.context.TenantContext;
import com.servicecloud.common.context.UserContext;
import com.servicecloud.common.util.JsonUtils;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.Set;

/**
 * 操作审计切面: 记录关键写操作(谁在什么租户下对哪个接口做了什么, 入参与结果)
 * 敏感字段(password/secret/token)自动脱敏, 入参超过 2KB 截断
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class AuditLogAspect {

    private static final Set<String> SENSITIVE_HINTS = Set.of(
            "password", "pwd", "secret", "token", "appSecret", "idempotency-key");
    private static final int PARAMS_MAX_LEN = 2048;

    private final AuditLogMapper auditLogMapper;

    @Around("@annotation(auditLog)")
    public Object around(ProceedingJoinPoint pjp, AuditLog auditLog) throws Throwable {
        long start = System.currentTimeMillis();
        try {
            Object result = pjp.proceed();
            save(pjp, auditLog, start, true, null);
            return result;
        } catch (Throwable t) {
            save(pjp, auditLog, start, false, t.getMessage());
            throw t;
        }
    }

    private void save(ProceedingJoinPoint pjp, AuditLog auditLog,
                      long start, boolean success, String errorMsg) {
        try {
            AuditLogRecord record = new AuditLogRecord();
            record.setTenantId(TenantContext.tenantId());
            record.setUserId(UserContext.userIdOrNull());
            record.setUserName(UserContext.get() == null ? null : UserContext.get().getUserName());
            record.setAction(auditLog.action());
            record.setDescription(auditLog.description());
            record.setMethod(pjp.getSignature().getDeclaringTypeName() + "#" + pjp.getSignature().getName());
            record.setParams(truncate(maskArgs(pjp.getArgs())));
            record.setSuccess(success ? 1 : 0);
            record.setErrorMsg(errorMsg);
            record.setCostMs(System.currentTimeMillis() - start);

            HttpServletRequest request = currentRequest();
            if (request != null) {
                record.setRequestUri(request.getRequestURI());
                record.setHttpMethod(request.getMethod());
                record.setIp(clientIp(request));
            }
            auditLogMapper.insert(record);
        } catch (Exception e) {
            // 审计失败不阻塞业务, 但需要告警(生产接入告警系统)
            log.error("audit log save failed", e);
        }
    }

    private String maskArgs(Object[] args) {
        if (args == null) {
            return null;
        }
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < args.length; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            Object arg = args[i];
            if (arg == null || arg instanceof HttpServletRequest
                    || arg instanceof MultipartFile || arg instanceof jakarta.servlet.http.HttpServletResponse) {
                sb.append("-");
                continue;
            }
            String json = JsonUtils.toJson(arg);
            for (String hint : SENSITIVE_HINTS) {
                json = json.replaceAll("(?i)(\"" + hint + "\"\\s*:\\s*\")[^\"]*(\")", "$1***$2");
            }
            sb.append(json);
        }
        return sb.append("]").toString();
    }

    private String truncate(String value) {
        if (value == null) {
            return null;
        }
        return value.length() > PARAMS_MAX_LEN ? value.substring(0, PARAMS_MAX_LEN) : value;
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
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
    public @interface AuditLog {
        /** 操作类型, 如 CREATE/UPDATE/DELETE/ASSIGN */
        String action();

        /** 操作描述, 如 "创建工单" */
        String description();
    }
}
