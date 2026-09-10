package com.servicecloud.infra.config;

import com.servicecloud.common.security.JwtUtil;
import com.servicecloud.infra.push.PushGatewayClient;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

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
}
