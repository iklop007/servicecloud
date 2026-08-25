package com.servicecloud.common.context;

public final class Constants {

    private Constants() {
    }

    /** 平台租户 ID, 平台管理员所属 */
    public static final long PLATFORM_TENANT_ID = 0L;

    public static final String HEADER_TENANT_ID = "X-Tenant-Id";
    public static final String HEADER_TRACE_ID = "X-Trace-Id";
    /** 内部服务间调用鉴权头 */
    public static final String HEADER_INTERNAL_TOKEN = "X-Internal-Token";
    /** 幂等请求头 */
    public static final String HEADER_IDEMPOTENCY_KEY = "Idempotency-Key";

    public static final String MDC_TRACE_ID = "traceId";

    // 事件主题
    public static final String EVENT_TOPIC_TICKET = "servicecloud.ticket";
    public static final String EVENT_TOPIC_WORKFLOW = "servicecloud.workflow";
}
