package com.servicecloud.iam.controller;

import com.servicecloud.common.core.R;
import com.servicecloud.iam.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 内部接口: 供 workflow 服务解析审批人(按角色查用户), InternalApiInterceptor 鉴权
 * 租户上下文取请求头 X-Tenant-Id
 */
@RestController
@RequestMapping("/internal/users")
@RequiredArgsConstructor
public class UserInternalController {

    private final SysUserMapper userMapper;

    @GetMapping("/role/{roleCode}")
    public R<List<Map<String, Object>>> usersByRole(@PathVariable String roleCode) {
        return R.ok(userMapper.selectByRoleCode(roleCode));
    }
}
