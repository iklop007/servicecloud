package com.servicecloud.infra.feign;

import com.fasterxml.jackson.core.type.TypeReference;
import com.servicecloud.common.core.BizException;
import com.servicecloud.common.core.R;
import com.servicecloud.common.util.JsonUtils;
import feign.Response;
import feign.codec.ErrorDecoder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * Feign 异常解码: 把下游的业务错误码还原为 BizException, 保留错误语义
 * 而不是笼统的 "500 远程调用失败"
 */
@Slf4j
@Component
public class FeignErrorDecoder implements ErrorDecoder {

    @Override
    public Exception decode(String methodKey, Response response) {
        try {
            String body = new String(response.body().asInputStream().readAllBytes(), StandardCharsets.UTF_8);
            R<Object> r = JsonUtils.fromJson(body, new TypeReference<>() {
            });
            if (r != null && r.getMsg() != null) {
                return new BizException(r.getCode(), response.status(), r.getMsg());
            }
        } catch (Exception e) {
            log.warn("decode feign error failed, methodKey={}, status={}", methodKey, response.status());
        }
        return new BizException(50000, response.status(), "远程服务调用失败: " + methodKey);
    }
}
