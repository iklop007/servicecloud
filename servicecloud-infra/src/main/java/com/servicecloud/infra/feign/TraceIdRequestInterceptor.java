package com.servicecloud.infra.feign;

import com.servicecloud.common.context.Constants;
import com.servicecloud.common.context.TenantContext;
import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

/**
 * Feign 调用透传: traceId(链路串联) + 租户上下文(跨服务租户隔离)
 */
@Component
public class TraceIdRequestInterceptor implements RequestInterceptor {

    @Override
    public void apply(RequestTemplate template) {
        String traceId = MDC.get(Constants.MDC_TRACE_ID);
        if (traceId != null) {
            template.header(Constants.HEADER_TRACE_ID, traceId);
        }
        Long tenantId = TenantContext.tenantId();
        if (tenantId != null) {
            template.header(Constants.HEADER_TENANT_ID, String.valueOf(tenantId));
        }
    }
}
