package com.servicecloud.iam.service;

import com.servicecloud.common.context.UserContext;
import com.servicecloud.common.core.BizException;
import com.servicecloud.common.core.ErrorCode;
import com.servicecloud.common.security.JwtUtil;
import com.servicecloud.common.security.LoginUser;
import com.servicecloud.iam.dto.LoginRequest;
import com.servicecloud.iam.dto.LoginResponse;
import com.servicecloud.iam.entity.SysLoginLog;
import com.servicecloud.iam.entity.SysTenant;
import com.servicecloud.iam.entity.SysUser;
import com.servicecloud.iam.mapper.SysLoginLogMapper;
import com.servicecloud.iam.mapper.SysRoleMapper;
import com.servicecloud.iam.mapper.SysTenantMapper;
import com.servicecloud.iam.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final SysUserMapper userMapper;
    private final SysTenantMapper tenantMapper;
    private final SysRoleMapper roleMapper;
    private final SysLoginLogMapper loginLogMapper;
    private final BCryptPasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    public LoginResponse login(LoginRequest request, String ip) {
        SysUser user = userMapper.selectByAccount(request.getAccount());
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            recordLoginLog(null, request.getAccount(), ip, 0, "账号或密码错误");
            throw new BizException(ErrorCode.LOGIN_FAILED);
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            recordLoginLog(user, request.getAccount(), ip, 0, "用户已被禁用");
            throw new BizException(ErrorCode.USER_DISABLED);
        }

        SysTenant tenant = null;
        if (user.getTenantId() != 0) {
            tenant = tenantMapper.selectById(user.getTenantId());
            if (tenant == null) {
                throw new BizException(ErrorCode.TENANT_NOT_FOUND);
            }
            if (tenant.getStatus() == null || tenant.getStatus() != 1) {
                recordLoginLog(user, request.getAccount(), ip, 0, "租户已被停用");
                throw new BizException(ErrorCode.TENANT_DISABLED);
            }
            if (tenant.getExpireAt() != null && tenant.getExpireAt().isBefore(LocalDateTime.now())) {
                recordLoginLog(user, request.getAccount(), ip, 0, "租户已到期");
                throw new BizException(ErrorCode.TENANT_DISABLED, "租户服务已到期，请联系销售续费");
            }
        }

        List<String> roles = roleMapper.selectRoleCodes(user.getId());
        LoginUser loginUser = LoginUser.builder()
                .userId(user.getId())
                .tenantId(user.getTenantId())
                .account(user.getAccount())
                .userName(user.getName())
                .roles(roles)
                .build();
        String token = jwtUtil.createToken(loginUser);

        user.setLastLoginAt(LocalDateTime.now());
        userMapper.updateById(user);
        recordLoginLog(user, request.getAccount(), ip, 1, "登录成功");

        return LoginResponse.builder()
                .token(token)
                .userId(user.getId())
                .tenantId(user.getTenantId())
                .account(user.getAccount())
                .name(user.getName())
                .tenantName(tenant == null ? "平台管理" : tenant.getName())
                .roles(roles)
                .platformAdmin(loginUser.isPlatformAdmin())
                .build();
    }

    public LoginResponse me() {
        LoginUser user = UserContext.get();
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        String tenantName = null;
        if (!user.isPlatformAdmin()) {
            SysTenant tenant = tenantMapper.selectById(user.getTenantId());
            tenantName = tenant == null ? null : tenant.getName();
        }
        return LoginResponse.builder()
                .userId(user.getUserId())
                .tenantId(user.getTenantId())
                .account(user.getAccount())
                .name(user.getUserName())
                .tenantName(tenantName == null ? "平台管理" : tenantName)
                .roles(user.getRoles())
                .platformAdmin(user.isPlatformAdmin())
                .build();
    }

    private void recordLoginLog(SysUser user, String account, String ip, int success, String msg) {
        SysLoginLog log = new SysLoginLog();
        log.setTenantId(user == null ? 0L : user.getTenantId());
        log.setUserId(user == null ? null : user.getId());
        log.setAccount(account);
        log.setIp(ip);
        log.setSuccess(success);
        log.setMsg(msg);
        loginLogMapper.insert(log);
    }
}
