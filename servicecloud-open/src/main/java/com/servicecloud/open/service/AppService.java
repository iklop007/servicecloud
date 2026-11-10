package com.servicecloud.open.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.servicecloud.common.core.BizException;
import com.servicecloud.common.core.ErrorCode;
import com.servicecloud.common.core.PageResult;
import com.servicecloud.common.util.AesUtils;
import com.servicecloud.common.util.SignUtils;
import com.servicecloud.open.entity.OpenApp;
import com.servicecloud.open.entity.OpenApiCallLog;
import com.servicecloud.open.mapper.OpenApiCallLogMapper;
import com.servicecloud.open.mapper.OpenAppMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * 开放平台应用管理
 * 安全说明: appSecret 落库前 AES 加密, 仅创建/重置时明文返回一次, 丢失只能重置
 */
@Service
@RequiredArgsConstructor
public class AppService {

    private final OpenAppMapper appMapper;
    private final OpenApiCallLogMapper callLogMapper;

    @Value("${servicecloud.open.aes-key}")
    private String aesKey;

    public PageResult<OpenApp> page(long page, long size) {
        Page<OpenApp> result = appMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<OpenApp>().orderByDesc(OpenApp::getCreatedAt));
        // 列表不返回任何密钥信息
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(),
                result.getRecords().stream().peek(a -> a.setAppSecret(null)).toList());
    }

    @Transactional
    public AppSecretVO create(String name, String description) {
        String appKey = "ak" + UUID.randomUUID().toString().replace("-", "").substring(0, 20);
        String appSecret = SignUtils.nonce().substring(0, 32);
        OpenApp app = new OpenApp();
        app.setName(name);
        app.setDescription(description);
        app.setAppKey(appKey);
        app.setAppSecret(AesUtils.encrypt(appSecret, aesKey));
        app.setStatus(1);
        app.setDailyQuota(10000L);
        appMapper.insert(app);
        return new AppSecretVO(app.getId(), appKey, appSecret);
    }

    public AppSecretVO rotateSecret(Long id) {
        OpenApp app = requireApp(id);
        String appSecret = SignUtils.nonce().substring(0, 32);
        app.setAppSecret(AesUtils.encrypt(appSecret, aesKey));
        appMapper.updateById(app);
        return new AppSecretVO(app.getId(), app.getAppKey(), appSecret);
    }

    public void updateStatus(Long id, Integer status) {
        OpenApp app = requireApp(id);
        app.setStatus(status == null || status != 1 ? 0 : 1);
        appMapper.updateById(app);
    }

    public void remove(Long id) {
        requireApp(id);
        appMapper.deleteById(id);
    }

    public PageResult<OpenApiCallLog> callLogs(Long appId, long page, long size) {
        OpenApp app = requireApp(appId);
        Page<OpenApiCallLog> result = callLogMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<OpenApiCallLog>()
                        .eq(OpenApiCallLog::getAppKey, app.getAppKey())
                        .orderByDesc(OpenApiCallLog::getCreatedAt));
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), result.getRecords());
    }

    private OpenApp requireApp(Long id) {
        OpenApp app = appMapper.selectById(id);
        if (app == null) {
            throw new BizException(ErrorCode.APP_NOT_FOUND);
        }
        return app;
    }

    public record AppSecretVO(Long id, String appKey, String appSecret) {
    }
}
