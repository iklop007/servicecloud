package com.servicecloud.open.service;

import com.servicecloud.common.core.ErrorCode;
import com.servicecloud.open.client.IamClient;
import com.servicecloud.open.entity.OpenApp;
import com.servicecloud.open.entity.OpenApiCallLog;
import com.servicecloud.open.mapper.OpenApiCallLogMapper;
import com.google.common.util.concurrent.RateLimiter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 开放 API 限流与调用记录
 * <p>
 * 限流策略: 单机令牌桶兜底(应用级 QPS), 配额取自套餐(apiQps, 经 iam 内部接口, 60s 本地缓存);
 * 生产网关层做集群限流(Sentinel), 此处为服务侧兜底, 双重防护
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ApiCallRecorder {

    private final OpenApiCallLogMapper callLogMapper;
    private final IamClient iamClient;

    private final Map<String, RateLimiter> limiters = new ConcurrentHashMap<>();
    private final Map<String, long[]> quotaCache = new ConcurrentHashMap<>();

    public void checkQuota(OpenApp app) {
        long qps = appQps(app);
        if (qps <= 0) {
            return;
        }
        RateLimiter limiter = limiters.computeIfAbsent(app.getAppKey(), k -> RateLimiter.create(qps));
        if (!limiter.tryAcquire()) {
            throw new com.servicecloud.common.core.BizException(ErrorCode.TOO_MANY_REQUESTS,
                    "应用调用超限(" + qps + " QPS), 请稍后重试或升级套餐");
        }
    }

    public void record(OpenApp app, String path, String method, int success,
                       int errorCode, String errorMsg, long costMs, String ip) {
        try {
            OpenApiCallLog log = new OpenApiCallLog();
            log.setTenantId(app.getTenantId());
            log.setAppKey(app.getAppKey());
            log.setApiPath(path);
            log.setHttpMethod(method);
            log.setSuccess(success);
            log.setErrorCode(errorCode);
            log.setErrorMsg(errorMsg);
            log.setCostMs(costMs);
            log.setIp(ip);
            callLogMapper.insert(log);
        } catch (Exception e) {
            // 记录失败不影响业务返回
            log.error("record api call failed", e);
        }
    }

    /** 套餐 QPS 配额, 本地缓存 60s 避免每次调用打 iam */
    private long appQps(OpenApp app) {
        long[] cached = quotaCache.computeIfAbsent(app.getAppKey(), k -> new long[]{-1, 0});
        synchronized (cached) {
            long now = System.currentTimeMillis();
            if (cached[0] == -1 || now - cached[1] > 60_000) {
                try {
                    var response = iamClient.quota(app.getTenantId());
                    Map<String, Long> quota = response == null ? null : response.getData();
                    cached[0] = quota == null ? 50 : quota.getOrDefault("apiQps", 50L);
                } catch (Exception e) {
                    // iam 不可用时使用默认兜底配额, 保证可用
                    log.warn("fetch quota failed, use default, appKey={}", app.getAppKey());
                    cached[0] = 50;
                }
                cached[1] = now;
            }
            return cached[0];
        }
    }
}
