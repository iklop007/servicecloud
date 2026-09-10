package com.servicecloud.infra.feign;

import com.servicecloud.common.context.Constants;
import com.servicecloud.infra.config.InfraProperties;
import feign.RequestInterceptor;
import feign.RequestTemplate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Feign 调用统一附加内部令牌, 下游 /internal/** 接口凭此鉴权
 * 与 TraceIdRequestInterceptor 配合完成跨服务调用链路的鉴权与追踪
 */
@Component
@RequiredArgsConstructor
public class InternalTokenRequestInterceptor implements RequestInterceptor {

    private final InfraProperties props;

    @Override
    public void apply(RequestTemplate template) {
        template.header(Constants.HEADER_INTERNAL_TOKEN, props.getSecurity().getInternalToken());
    }
}
