package com.servicecloud.iam.controller;

import com.servicecloud.common.core.PageResult;
import com.servicecloud.common.core.R;
import com.servicecloud.iam.dto.AssignRolesRequest;
import com.servicecloud.iam.dto.PasswordRequest;
import com.servicecloud.iam.dto.UserRequest;
import com.servicecloud.iam.service.UserService;
import com.servicecloud.iam.vo.RoleVO;
import com.servicecloud.iam.vo.UserVO;
import com.servicecloud.infra.audit.AuditLogAspect.AuditLog;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping("/users")
    public R<PageResult<UserVO>> page(@RequestParam(required = false) String keyword,
                                      @RequestParam(defaultValue = "1") long page,
                                      @RequestParam(defaultValue = "10") long size) {
        return R.ok(userService.page(keyword, page, size));
    }

    @PostMapping("/users")
    @AuditLog(action = "CREATE_USER", description = "创建用户")
    public R<Long> create(@Valid @RequestBody UserRequest request) {
        return R.ok(userService.create(request));
    }

    @PutMapping("/users/{id}")
    @AuditLog(action = "UPDATE_USER", description = "更新用户")
    public R<Void> update(@PathVariable Long id, @RequestBody UserRequest request) {
        userService.update(id, request);
        return R.ok();
    }

    @PutMapping("/users/{id}/password")
    @AuditLog(action = "RESET_PASSWORD", description = "重置密码")
    public R<Void> resetPassword(@PathVariable Long id, @Valid @RequestBody PasswordRequest request) {
        userService.resetPassword(id, request.getPassword());
        return R.ok();
    }

    @PutMapping("/users/{id}/roles")
    @AuditLog(action = "ASSIGN_ROLE", description = "分配角色")
    public R<Void> assignRoles(@PathVariable Long id, @Valid @RequestBody AssignRolesRequest request) {
        userService.assignRoles(id, request.getRoleCodes());
        return R.ok();
    }

    @GetMapping("/roles")
    public R<List<RoleVO>> roles() {
        return R.ok(userService.roles());
    }
}
