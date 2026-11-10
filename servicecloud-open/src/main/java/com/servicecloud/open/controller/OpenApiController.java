package com.servicecloud.open.controller;

import com.servicecloud.common.core.PageResult;
import com.servicecloud.common.core.R;
import com.servicecloud.open.client.TicketClient;
import com.servicecloud.open.entity.OpenApp;
import com.servicecloud.open.service.ApiCallRecorder;
import com.servicecloud.open.vo.OpenTicketVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 开放 API(v1): 签名鉴权见 OpenApiAuthFilter, 调用计费/审计见 ApiCallRecorder
 * 文档: /open/docs (Swagger UI)
 */
@Tag(name = "开放 API v1", description = "工单查询接口, 签名算法见平台接入文档")
@RestController
@RequestMapping("/open/v1")
@RequiredArgsConstructor
public class OpenApiController {

    private final TicketClient ticketClient;
    private final ApiCallRecorder recorder;

    @Operation(summary = "查询工单列表")
    @GetMapping("/tickets")
    public R<PageResult<OpenTicketVO>> tickets(@RequestParam(required = false) String status,
                                           @RequestParam(required = false) String keyword,
                                           @RequestParam(defaultValue = "1") long page,
                                           @RequestParam(defaultValue = "10") long size,
                                           HttpServletRequest request) {
        OpenApp app = (OpenApp) request.getAttribute("openApp");
        long start = System.currentTimeMillis();
        recorder.checkQuota(app);
        try {
            R<PageResult<OpenTicketVO>> result = ticketClient.page(status == null ? "" : status,
                    keyword == null ? "" : keyword, page, size);
            recorder.record(app, "/open/v1/tickets", "GET", 1, 0, null,
                    System.currentTimeMillis() - start, clientIp(request));
            return result;
        } catch (Exception e) {
            recorder.record(app, "/open/v1/tickets", "GET", 0, 50000, e.getMessage(),
                    System.currentTimeMillis() - start, clientIp(request));
            throw e;
        }
    }

    @Operation(summary = "健康检查(不校验签名之外的成本最低接口)")
    @GetMapping("/ping")
    public R<Map<String, Object>> ping(HttpServletRequest request) {
        OpenApp app = (OpenApp) request.getAttribute("openApp");
        recorder.record(app, "/open/v1/ping", "GET", 1, 0, null, 0, clientIp(request));
        return R.ok(Map.of("appKey", app.getAppKey(), "time", System.currentTimeMillis()));
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        return forwarded != null && !forwarded.isBlank() ? forwarded.split(",")[0].trim() : request.getRemoteAddr();
    }
}
