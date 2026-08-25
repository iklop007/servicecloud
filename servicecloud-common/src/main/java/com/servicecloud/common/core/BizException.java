package com.servicecloud.common.core;

import lombok.Getter;

@Getter
public class BizException extends RuntimeException {

    private final int code;
    private final int httpStatus;

    public BizException(ErrorCode error) {
        super(error.getMsg());
        this.code = error.getCode();
        this.httpStatus = error.getHttpStatus().value();
    }

    public BizException(ErrorCode error, String msg) {
        super(msg);
        this.code = error.getCode();
        this.httpStatus = error.getHttpStatus().value();
    }

    public BizException(int code, int httpStatus, String msg) {
        super(msg);
        this.code = code;
        this.httpStatus = httpStatus;
    }
}
