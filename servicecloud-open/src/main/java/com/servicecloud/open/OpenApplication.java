package com.servicecloud.open;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication(scanBasePackages = "com.servicecloud")
@MapperScan({"com.servicecloud.open.mapper", "com.servicecloud.infra.audit"})
@EnableFeignClients(basePackages = "com.servicecloud.open.client")
public class OpenApplication {

    public static void main(String[] args) {
        SpringApplication.run(OpenApplication.class, args);
    }
}
