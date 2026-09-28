package com.servicecloud.iam.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.incrementer.IdentifierGenerator;
import com.servicecloud.iam.entity.SysRole;
import com.servicecloud.iam.entity.SysTenant;
import com.servicecloud.iam.entity.SysUser;
import com.servicecloud.iam.entity.SysUserRole;
import com.servicecloud.iam.mapper.SysRoleMapper;
import com.servicecloud.iam.mapper.SysTenantMapper;
import com.servicecloud.iam.mapper.SysUserMapper;
import com.servicecloud.iam.mapper.SysUserRoleMapper;
import com.servicecloud.iam.service.QuotaService;
import com.servicecloud.common.util.JsonUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 演示环境种子数据(幂等): 平台管理员 + 演示租户(星云科技/云启物流) + 默认角色与用户
 * 生产环境由开通流程与运营后台初始化, 不依赖此组件
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements ApplicationRunner {

    private static final String DEMO_PASSWORD = "Admin@123";

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysTenantMapper tenantMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final IdentifierGenerator idGenerator;
    private final BCryptPasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        initPlatformAdmin();
        initDemoTenants();
        log.info("demo data initialized");
    }

    private void initPlatformAdmin() {
        if (userMapper.selectByAccount("admin") != null) {
            return;
        }
        Long roleId = idGenerator.nextId(null).longValue();
        SysRole role = new SysRole();
        role.setId(roleId);
        role.setTenantId(0L);
        role.setCode("PLATFORM_ADMIN");
        role.setName("平台管理员");
        role.setDescription("平台运营最高权限");
        roleMapper.insert(role);

        Long userId = idGenerator.nextId(null).longValue();
        SysUser admin = new SysUser();
        admin.setId(userId);
        admin.setTenantId(0L);
        admin.setAccount("admin");
        admin.setName("平台管理员");
        admin.setStatus(1);
        admin.setPassword(passwordEncoder.encode(DEMO_PASSWORD));
        userMapper.insert(admin);

        bindRole(userId, roleId, 0L);
    }

    private void initDemoTenants() {
        Long nebulaId = ensureTenant("nebula", "星云科技", "ULTIMATE");
        if (nebulaId != null) {
            Long adminRole = ensureTenantRole(nebulaId, "TENANT_ADMIN", "租户管理员", "租户内最高权限");
            Long managerRole = ensureTenantRole(nebulaId, "MANAGER", "服务主管", "工单审批与服务质量监管");
            Long agentRole = ensureTenantRole(nebulaId, "AGENT", "客服专员", "工单处理");

            ensureUser(nebulaId, "wangwei", "王伟", List.of(adminRole, managerRole));
            ensureUser(nebulaId, "zhangming", "张明", List.of(managerRole));
            ensureUser(nebulaId, "lina", "李娜", List.of(agentRole));
            ensureUser(nebulaId, "chenjie", "陈杰", List.of(agentRole));
        }

        Long yunqiId = ensureTenant("yunqi", "云启物流", "PRO");
        if (yunqiId != null) {
            Long adminRole = ensureTenantRole(yunqiId, "TENANT_ADMIN", "租户管理员", "租户内最高权限");
            Long agentRole = ensureTenantRole(yunqiId, "AGENT", "客服专员", "工单处理");
            ensureUser(yunqiId, "hejun", "何军", List.of(adminRole));
            ensureUser(yunqiId, "xiaomei", "王小美", List.of(agentRole));
        }
    }

    private Long ensureTenant(String code, String name, String plan) {
        if (tenantMapper.selectCount(new LambdaQueryWrapper<SysTenant>().eq(SysTenant::getCode, code)) > 0) {
            return null;
        }
        Long tenantId = idGenerator.nextId(null).longValue();
        SysTenant tenant = new SysTenant();
        tenant.setId(tenantId);
        tenant.setTenantId(tenantId);
        tenant.setCode(code);
        tenant.setName(name);
        tenant.setPlan(plan);
        tenant.setStatus(1);
        tenant.setQuota(JsonUtils.toJson(QuotaService.quotaOfPlan(plan)));
        tenant.setContact("演示联系人");
        tenant.setPhone("13800000000");
        tenantMapper.insert(tenant);
        return tenantId;
    }

    private Long ensureTenantRole(Long tenantId, String code, String name, String description) {
        SysRole exists = roleMapper.selectOne(new LambdaQueryWrapper<SysRole>()
                .eq(SysRole::getTenantId, tenantId).eq(SysRole::getCode, code));
        if (exists != null) {
            return exists.getId();
        }
        Long roleId = idGenerator.nextId(null).longValue();
        SysRole role = new SysRole();
        role.setId(roleId);
        role.setTenantId(tenantId);
        role.setCode(code);
        role.setName(name);
        role.setDescription(description);
        roleMapper.insert(role);
        return roleId;
    }

    private void ensureUser(Long tenantId, String account, String name, List<Long> roleIds) {
        if (userMapper.selectByAccount(account) != null) {
            return;
        }
        Long userId = idGenerator.nextId(null).longValue();
        SysUser user = new SysUser();
        user.setId(userId);
        user.setTenantId(tenantId);
        user.setAccount(account);
        user.setName(name);
        user.setStatus(1);
        user.setPassword(passwordEncoder.encode(DEMO_PASSWORD));
        userMapper.insert(user);
        for (Long roleId : roleIds) {
            bindRole(userId, roleId, tenantId);
        }
    }

    private void bindRole(Long userId, Long roleId, Long tenantId) {
        SysUserRole ur = new SysUserRole();
        ur.setTenantId(tenantId);
        ur.setUserId(userId);
        ur.setRoleId(roleId);
        userRoleMapper.insert(ur);
    }
}
