package com.servicecloud.agent;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication(scanBasePackages = "com.servicecloud")
@MapperScan({"com.servicecloud.agent.mapper", "com.servicecloud.infra.audit"})
@EnableFeignClients(basePackages = "com.servicecloud.agent.client")
public class AgentApplication {

    public static void main(String[] args) {
        SpringApplication.run(AgentApplication.class, args);
    }
}
