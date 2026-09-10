package com.servicecloud.infra.audit;

import com.baomidou.mybatisplus.annotation.TableName;
import com.servicecloud.common.model.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 操作审计日志(全平台共享表)
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_audit_log")
public class AuditLogRecord extends BaseEntity {

    private Long userId;
    private String userName;
    private String action;
    private String description;
    /** 类#方法 */
    private String method;
    private String requestUri;
    private String httpMethod;
    /** 入参(敏感字段已脱敏, 截断 2KB) */
    private String params;
    private Integer success;
    private String errorMsg;
    private String ip;
    private Long costMs;
}
