package com.servicecloud.open.controller;

import com.servicecloud.common.core.PageResult;
import com.servicecloud.common.core.R;
import com.servicecloud.infra.audit.AuditLogAspect.AuditLog;
import com.servicecloud.open.entity.OpenApp;
import com.servicecloud.open.entity.OpenApiCallLog;
import com.servicecloud.open.service.AppService;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 开放平台控制台(登录态): 应用管理、调用日志
 */
@RestController
@RequestMapping("/api/console")
@RequiredArgsConstructor
public class ConsoleController {

    private final AppService appService;

    @GetMapping("/apps")
    public R<PageResult<OpenApp>> page(@RequestParam(defaultValue = "1") long page,
                                       @RequestParam(defaultValue = "10") long size) {
        return R.ok(appService.page(page, size));
    }

    @PostMapping("/apps")
    @AuditLog(action = "CREATE_OPEN_APP", description = "创建开放平台应用")
    public R<AppService.AppSecretVO> create(@RequestBody AppRequest request) {
        return R.ok(appService.create(request.name, request.description));
    }

    @PostMapping("/apps/{id}/rotate-secret")
    @AuditLog(action = "ROTATE_APP_SECRET", description = "重置应用密钥")
    public R<AppService.AppSecretVO> rotateSecret(@PathVariable Long id) {
        return R.ok(appService.rotateSecret(id));
    }

    @PutMapping("/apps/{id}/status")
    @AuditLog(action = "UPDATE_APP_STATUS", description = "变更应用状态")
    public R<Void> updateStatus(@PathVariable Long id, @RequestBody Map<String, Integer> body) {
        appService.updateStatus(id, body.get("status"));
        return R.ok();
    }

    @DeleteMapping("/apps/{id}")
    @AuditLog(action = "DELETE_OPEN_APP", description = "删除开放平台应用")
    public R<Void> remove(@PathVariable Long id) {
        appService.remove(id);
        return R.ok();
    }

    @GetMapping("/apps/{id}/call-logs")
    public R<PageResult<OpenApiCallLog>> callLogs(@PathVariable Long id,
                                                  @RequestParam(defaultValue = "1") long page,
                                                  @RequestParam(defaultValue = "10") long size) {
        return R.ok(appService.callLogs(id, page, size));
    }

    @Data
    public static class AppRequest {
        @NotBlank(message = "应用名称不能为空")
        private String name;
        private String description;
    }
}
