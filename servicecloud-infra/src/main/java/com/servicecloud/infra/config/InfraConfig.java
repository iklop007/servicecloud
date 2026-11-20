package com.servicecloud.infra.config;

import com.servicecloud.common.context.TenantContext;
import com.servicecloud.common.context.UserContext;
import com.servicecloud.common.security.JwtUtil;
import com.servicecloud.common.security.LoginUser;
import com.servicecloud.infra.push.PushGatewayClient;
import org.slf4j.MDC;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskDecorator;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.client.RestClient;

import java.util.Map;
import java.util.concurrent.Executor;

@Configuration
@EnableConfigurationProperties(InfraProperties.class)
public class InfraConfig {

    @Bean
    public JwtUtil jwtUtil(InfraProperties props) {
        return new JwtUtil(
                props.getSecurity().getJwtSecret(),
                props.getSecurity().getJwtExpireHours());
    }

    @Bean
    public RestClient internalRestClient() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(2000);
        factory.setReadTimeout(5000);
        return RestClient.builder().requestFactory(factory).build();
    }

    @Bean
    public PushGatewayClient pushGatewayClient(InfraProperties props, RestClient restClient) {
        return new PushGatewayClient(props.getPush(), props.getSecurity().getInternalToken(), restClient);
    }

    /**
     * 业务异步执行器: 透传登录态/租户/traceId 等 ThreadLocal 上下文(SSE 推送、Agent 编排等场景)
     * 注意: 不要用裸 new Thread, ThreadLocal 上下文不随线程传递, 会导致鉴权与租户隔离失效
     */
    @Bean("contextExecutor")
    public Executor contextExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(16);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("sc-context-");
        executor.setTaskDecorator(new ContextTaskDecorator());
        executor.initialize();
        return executor;
    }

    private static class ContextTaskDecorator implements TaskDecorator {
        @Override
        public Runnable decorate(Runnable runnable) {
            LoginUser user = UserContext.get();
            Long tenantId = TenantContext.tenantId();
            Map<String, String> mdc = MDC.getCopyOfContextMap();
            return () -> {
                if (mdc != null) {
                    MDC.setContextMap(mdc);
                }
                if (user != null) {
                    UserContext.set(user);
                }
                if (tenantId != null) {
                    TenantContext.set(tenantId, null);
                }
                try {
                    runnable.run();
                } finally {
                    UserContext.clear();
                    TenantContext.clear();
                    MDC.clear();
                }
            };
        }
    }
}
