package com.servicecloud.common.core;

import lombok.Data;

/**
 * 统一响应体
 * code=0 表示成功，业务错误码见 {@link ErrorCode}
 */
@Data
public class R<T> {

    private int code;
    private String msg;
    private T data;
    private String traceId;

    public static <T> R<T> ok() {
        return build(ErrorCode.SUCCESS, null);
    }

    public static <T> R<T> ok(T data) {
        return build(ErrorCode.SUCCESS, data);
    }

    public static <T> R<T> fail(ErrorCode error) {
        return build(error, null);
    }

    public static <T> R<T> fail(ErrorCode error, String msg) {
        R<T> r = new R<>();
        r.code = error.getCode();
        r.msg = msg;
        return r;
    }

    public static <T> R<T> fail(int code, String msg) {
        R<T> r = new R<>();
        r.code = code;
        r.msg = msg;
        return r;
    }

    private static <T> R<T> build(ErrorCode error, T data) {
        R<T> r = new R<>();
        r.code = error.getCode();
        r.msg = error.getMsg();
        r.data = data;
        return r;
    }
}
