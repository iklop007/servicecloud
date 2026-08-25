package com.servicecloud.common.core;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor
public enum ErrorCode {

    SUCCESS(0, "成功", HttpStatus.OK),

    // 通用
    BAD_REQUEST(40000, "参数错误", HttpStatus.BAD_REQUEST),
    UNAUTHORIZED(40100, "未登录或登录已过期", HttpStatus.UNAUTHORIZED),
    FORBIDDEN(40300, "无权限操作", HttpStatus.FORBIDDEN),
    NOT_FOUND(40400, "资源不存在", HttpStatus.NOT_FOUND),
    CONFLICT(40900, "资源冲突", HttpStatus.CONFLICT),
    TOO_MANY_REQUESTS(42900, "请求过于频繁，请稍后重试", HttpStatus.TOO_MANY_REQUESTS),
    INTERNAL_ERROR(50000, "系统繁忙，请稍后重试", HttpStatus.INTERNAL_SERVER_ERROR),

    // 租户 20xxx
    TENANT_NOT_FOUND(20001, "租户不存在", HttpStatus.NOT_FOUND),
    TENANT_DISABLED(20002, "租户已被停用，请联系客服", HttpStatus.FORBIDDEN),
    TENANT_CODE_EXISTS(20003, "租户编码已存在", HttpStatus.CONFLICT),
    QUOTA_EXCEEDED(20004, "资源配额已达上限", HttpStatus.FORBIDDEN),

    // 用户 21xxx
    USER_NOT_FOUND(21001, "用户不存在", HttpStatus.NOT_FOUND),
    USER_DISABLED(21002, "用户已被禁用", HttpStatus.FORBIDDEN),
    LOGIN_FAILED(21003, "账号或密码错误", HttpStatus.UNAUTHORIZED),
    ACCOUNT_EXISTS(21004, "账号已存在", HttpStatus.CONFLICT),
    TOKEN_INVALID(21005, "令牌无效", HttpStatus.UNAUTHORIZED),

    // 工单 30xxx
    TICKET_NOT_FOUND(30001, "工单不存在", HttpStatus.NOT_FOUND),
    TICKET_STATE_FORBIDDEN(30002, "当前状态不允许该操作", HttpStatus.CONFLICT),
    TICKET_CATEGORY_NOT_FOUND(30003, "工单分类不存在", HttpStatus.NOT_FOUND),

    // 流程 31xxx
    WORKFLOW_NOT_FOUND(31001, "流程不存在", HttpStatus.NOT_FOUND),
    WORKFLOW_DEF_INVALID(31002, "流程定义不合法", HttpStatus.BAD_REQUEST),
    WORKFLOW_TASK_NOT_FOUND(31003, "审批任务不存在", HttpStatus.NOT_FOUND),
    WORKFLOW_TASK_HANDLED(31004, "审批任务已处理", HttpStatus.CONFLICT),

    // 开放平台 32xxx
    APP_NOT_FOUND(32001, "应用不存在", HttpStatus.NOT_FOUND),
    APP_DISABLED(32002, "应用已被禁用", HttpStatus.FORBIDDEN),
    SIGN_INVALID(32003, "签名校验失败", HttpStatus.UNAUTHORIZED),
    SIGN_EXPIRED(32004, "请求时间戳已过期", HttpStatus.UNAUTHORIZED),
    REPLAY_REJECTED(32005, "重复请求，请检查 nonce", HttpStatus.CONFLICT),

    // Agent 33xxx
    AGENT_SESSION_NOT_FOUND(33001, "会话不存在", HttpStatus.NOT_FOUND),
    AGENT_TOOL_ERROR(33002, "工具调用失败", HttpStatus.INTERNAL_SERVER_ERROR);

    private final int code;
    private final String msg;
    private final HttpStatus httpStatus;
}
