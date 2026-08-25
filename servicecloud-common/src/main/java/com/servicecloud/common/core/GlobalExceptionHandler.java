package com.servicecloud.common.core;

import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BizException.class)
    public ResponseEntity<R<Void>> handleBiz(BizException e) {
        R<Void> r = R.fail(e.getCode(), e.getMessage());
        r.setTraceId(MDC.get("traceId"));
        return ResponseEntity.status(e.getHttpStatus()).body(r);
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, BindException.class})
    public ResponseEntity<R<Void>> handleValidation(BindException e) {
        FieldError fe = e.getBindingResult().getFieldError();
        String msg = fe == null ? ErrorCode.BAD_REQUEST.getMsg() : fe.getField() + " " + fe.getDefaultMessage();
        R<Void> r = R.fail(ErrorCode.BAD_REQUEST, msg);
        r.setTraceId(MDC.get("traceId"));
        return ResponseEntity.status(ErrorCode.BAD_REQUEST.getHttpStatus()).body(r);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<R<Void>> handleUnreadable(HttpMessageNotReadableException e) {
        R<Void> r = R.fail(ErrorCode.BAD_REQUEST, "请求体格式错误");
        r.setTraceId(MDC.get("traceId"));
        return ResponseEntity.status(400).body(r);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<R<Void>> handleUnknown(Exception e) {
        log.error("unexpected error", e);
        R<Void> r = R.fail(ErrorCode.INTERNAL_ERROR);
        r.setTraceId(MDC.get("traceId"));
        return ResponseEntity.status(500).body(r);
    }
}
