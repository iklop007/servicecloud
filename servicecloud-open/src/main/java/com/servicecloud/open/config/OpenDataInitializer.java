package com.servicecloud.open.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.servicecloud.common.util.AesUtils;
import com.servicecloud.common.util.SignUtils;
import com.servicecloud.infra.tenant.TenantCodeResolver;
import com.servicecloud.open.entity.OpenApp;
import com.servicecloud.open.mapper.OpenAppMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * 演示环境种子数据(幂等): 为演示租户初始化一个示例应用
 * appKey: demo-nebula-app / appSecret: DemoSecret@2026
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OpenDataInitializer implements ApplicationRunner {

    private final OpenAppMapper appMapper;
    private final TenantCodeResolver tenantCodeResolver;

    @Value("${servicecloud.open.aes-key}")
    private String aesKey;

    @Override
    public void run(ApplicationArguments args) {
        Long nebulaId = tenantCodeResolver.tenantIdByCode("nebula");
        if (nebulaId == null) {
            log.warn("demo tenant not ready, skip open seed");
            return;
        }
        if (appMapper.selectCount(new LambdaQueryWrapper<OpenApp>()
                .eq(OpenApp::getAppKey, "demo-nebula-app")) > 0) {
            return;
        }
        OpenApp app = new OpenApp();
        app.setTenantId(nebulaId);
        app.setName("演示接入应用");
        app.setDescription("星云科技工单系统对接示例");
        app.setAppKey("demo-nebula-app");
        app.setAppSecret(AesUtils.encrypt("DemoSecret@2026", aesKey));
        app.setStatus(1);
        app.setDailyQuota(100000L);
        appMapper.insert(app);
        log.info("open demo app seeded for tenant {}", nebulaId);
    }
}
