package com.servicecloud.iam.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.servicecloud.common.context.TenantContext;
import com.servicecloud.common.core.BizException;
import com.servicecloud.common.core.ErrorCode;
import com.servicecloud.common.core.PageResult;
import com.servicecloud.iam.dto.UserRequest;
import com.servicecloud.iam.entity.SysRole;
import com.servicecloud.iam.entity.SysUser;
import com.servicecloud.iam.entity.SysUserRole;
import com.servicecloud.iam.mapper.SysRoleMapper;
import com.servicecloud.iam.mapper.SysUserMapper;
import com.servicecloud.iam.mapper.SysUserRoleMapper;
import com.servicecloud.iam.vo.UserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserService {

    /** 新建用户默认初始密码 */
    private static final String DEFAULT_PASSWORD = "Admin@123";

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final BCryptPasswordEncoder passwordEncoder;
    private final QuotaService quotaService;

    public PageResult<UserVO> page(String keyword, long page, long size) {
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w.like(SysUser::getAccount, keyword).or().like(SysUser::getName, keyword));
        }
        wrapper.orderByDesc(SysUser::getCreatedAt);
        Page<SysUser> result = userMapper.selectPage(new Page<>(page, size), wrapper);

        // 用户量级小, 角色信息逐行查询即可; 量级上来后改为批量 IN 查询 + 本地组装
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(),
                result.getRecords(), u -> toVO(u, roleMapper.selectRoleCodes(u.getId())));
    }

    @Transactional
    public Long create(UserRequest request) {
        Long tenantId = TenantContext.tenantId();
        if (tenantId == null) {
            throw new BizException(ErrorCode.FORBIDDEN, "请先切换到目标租户");
        }
        if (userMapper.selectByAccount(request.getAccount()) != null) {
            throw new BizException(ErrorCode.ACCOUNT_EXISTS);
        }
        // 套餐配额校验: 用户数上限
        quotaService.checkUserQuota(tenantId, userMapper.selectCount(null));

        SysUser user = new SysUser();
        user.setAccount(request.getAccount());
        user.setName(request.getName());
        user.setPhone(request.getPhone());
        user.setStatus(1);
        // TODO 首登强制改密: 与短信/邮件服务打通后启用 lastPasswordResetAt 标记
        user.setPassword(passwordEncoder.encode(
                StringUtils.hasText(request.getPassword()) ? request.getPassword() : DEFAULT_PASSWORD));
        userMapper.insert(user);

        assignRolesInternal(user.getId(), request.getRoles());
        return user.getId();
    }

    public void update(Long id, UserRequest request) {
        SysUser user = requireUser(id);
        if (StringUtils.hasText(request.getName())) {
            user.setName(request.getName());
        }
        user.setPhone(request.getPhone());
        if (request.getStatus() != null) {
            user.setStatus(request.getStatus());
        }
        userMapper.updateById(user);
    }

    public void resetPassword(Long id, String newPassword) {
        SysUser user = requireUser(id);
        user.setPassword(passwordEncoder.encode(newPassword));
        userMapper.updateById(user);
    }

    @Transactional
    public void assignRoles(Long userId, List<String> roleCodes) {
        requireUser(userId);
        assignRolesInternal(userId, roleCodes);
    }

    public List<com.servicecloud.iam.vo.RoleVO> roles() {
        Long tenantId = TenantContext.tenantId();
        LambdaQueryWrapper<SysRole> wrapper = new LambdaQueryWrapper<SysRole>()
                .eq(tenantId == null, SysRole::getTenantId, 0)
                .orderByAsc(SysRole::getCode);
        // 租户用户查租户角色; 平台管理员(未切换租户)查平台角色
        return roleMapper.selectList(wrapper).stream().map(r -> {
            com.servicecloud.iam.vo.RoleVO vo = new com.servicecloud.iam.vo.RoleVO();
            vo.setId(r.getId());
            vo.setCode(r.getCode());
            vo.setName(r.getName());
            vo.setDescription(r.getDescription());
            return vo;
        }).toList();
    }

    private void assignRolesInternal(Long userId, List<String> roleCodes) {
        if (roleCodes == null || roleCodes.isEmpty()) {
            return;
        }
        Long tenantId = TenantContext.tenantId();
        // 校验角色属于当前租户(平台管理员分配平台角色同理), 防止越权分配跨租户角色
        List<SysRole> roles = roleMapper.selectList(new LambdaQueryWrapper<SysRole>().in(SysRole::getCode, roleCodes));
        Map<String, SysRole> roleByCode = roles.stream().collect(Collectors.toMap(SysRole::getCode, Function.identity()));
        for (String code : roleCodes) {
            SysRole role = roleByCode.get(code);
            if (role == null || !role.getTenantId().equals(tenantId)) {
                throw new BizException(ErrorCode.BAD_REQUEST, "角色不存在: " + code);
            }
        }
        userRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getUserId, userId));
        for (String code : roleCodes) {
            SysUserRole ur = new SysUserRole();
            ur.setUserId(userId);
            ur.setRoleId(roleByCode.get(code).getId());
            userRoleMapper.insert(ur);
        }
    }

    private SysUser requireUser(Long id) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw new BizException(ErrorCode.USER_NOT_FOUND);
        }
        return user;
    }

    private UserVO toVO(SysUser user, List<String> roles) {
        UserVO vo = new UserVO();
        vo.setId(user.getId());
        vo.setAccount(user.getAccount());
        vo.setName(user.getName());
        vo.setPhone(user.getPhone());
        vo.setStatus(user.getStatus());
        vo.setRoles(roles);
        vo.setLastLoginAt(user.getLastLoginAt());
        vo.setCreatedAt(user.getCreatedAt());
        return vo;
    }
}
