package com.servicecloud.iam.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.incrementer.IdentifierGenerator;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.servicecloud.common.context.TenantContext;
import com.servicecloud.common.core.BizException;
import com.servicecloud.common.core.ErrorCode;
import com.servicecloud.common.core.PageResult;
import com.servicecloud.common.util.JsonUtils;
import com.servicecloud.iam.dto.TenantRequest;
import com.servicecloud.iam.entity.SysRole;
import com.servicecloud.iam.entity.SysTenant;
import com.servicecloud.iam.entity.SysUser;
import com.servicecloud.iam.mapper.SysRoleMapper;
import com.servicecloud.iam.mapper.SysTenantMapper;
import com.servicecloud.iam.mapper.SysUserMapper;
import com.servicecloud.iam.mapper.SysUserRoleMapper;
import com.servicecloud.iam.entity.SysUserRole;
import com.servicecloud.iam.vo.TenantVO;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class TenantService {

    private static final String DEFAULT_ADMIN_PASSWORD = "Admin@123";

    private final SysTenantMapper tenantMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserMapper userMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final IdentifierGenerator idGenerator;
    private final BCryptPasswordEncoder passwordEncoder;

    public PageResult<TenantVO> page(String keyword, long page, long size) {
        LambdaQueryWrapper<SysTenant> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w.like(SysTenant::getCode, keyword).or().like(SysTenant::getName, keyword));
        }
        wrapper.orderByDesc(SysTenant::getCreatedAt);
        Page<SysTenant> result = tenantMapper.selectPage(new Page<>(page, size), wrapper);
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(),
                result.getRecords(), this::toVO);
    }

    /**
     * 租户开通: 建租户 + 初始化默认角色 + 创建租户管理员账号
     */
    @Transactional
    public Long create(TenantRequest request) {
        if (tenantMapper.selectCount(new LambdaQueryWrapper<SysTenant>().eq(SysTenant::getCode, request.getCode())) > 0) {
            throw new BizException(ErrorCode.TENANT_CODE_EXISTS);
        }
        Long tenantId = idGenerator.nextId(null).longValue();

        SysTenant tenant = new SysTenant();
        tenant.setId(tenantId);
        tenant.setTenantId(tenantId);
        tenant.setCode(request.getCode());
        tenant.setName(request.getName());
        tenant.setPlan(request.getPlan());
        tenant.setStatus(1);
        tenant.setQuota(JsonUtils.toJson(QuotaService.quotaOfPlan(request.getPlan())));
        tenant.setContact(request.getContact());
        tenant.setPhone(request.getPhone());
        tenantMapper.insert(tenant);

        Long tenantAdminRoleId = initRoles(tenantId);
        initAdminUser(tenantId, request.getCode(), tenantAdminRoleId);
        return tenantId;
    }

    public void updateStatus(Long id, Integer status) {
        SysTenant tenant = requireTenant(id);
        tenant.setStatus(status == null || status != 1 ? 0 : 1);
        tenantMapper.updateById(tenant);
    }

    public void update(Long id, TenantRequest request) {
        SysTenant tenant = requireTenant(id);
        if (StringUtils.hasText(request.getName())) {
            tenant.setName(request.getName());
        }
        if (StringUtils.hasText(request.getPlan()) && !request.getPlan().equals(tenant.getPlan())) {
            tenant.setPlan(request.getPlan());
            // 升级套餐刷新配额, 已超出部分不回收, 由续费/降级流程另行处理
            tenant.setQuota(JsonUtils.toJson(QuotaService.quotaOfPlan(request.getPlan())));
        }
        tenant.setContact(request.getContact());
        tenant.setPhone(request.getPhone());
        tenantMapper.updateById(tenant);
    }

    public TenantVO current() {
        Long tenantId = TenantContext.tenantId();
        if (tenantId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "平台账号无租户信息");
        }
        return toVO(requireTenant(tenantId));
    }

    private Long initRoles(Long tenantId) {
        String[][] roles = {
                {"TENANT_ADMIN", "租户管理员", "租户内最高权限, 可管理用户与配置"},
                {"MANAGER", "服务主管", "负责工单审批与服务质量监管"},
                {"AGENT", "客服专员", "负责工单处理"}
        };
        Long tenantAdminRoleId = null;
        for (String[] role : roles) {
            SysRole r = new SysRole();
            r.setTenantId(tenantId);
            r.setCode(role[0]);
            r.setName(role[1]);
            r.setDescription(role[2]);
            roleMapper.insert(r);
            if ("TENANT_ADMIN".equals(role[0])) {
                tenantAdminRoleId = r.getId();
            }
        }
        return tenantAdminRoleId;
    }

    private void initAdminUser(Long tenantId, String tenantCode, Long tenantAdminRoleId) {
        SysUser admin = new SysUser();
        admin.setTenantId(tenantId);
        admin.setAccount(tenantCode + "_admin");
        admin.setName("租户管理员");
        admin.setStatus(1);
        admin.setPassword(passwordEncoder.encode(DEFAULT_ADMIN_PASSWORD));
        userMapper.insert(admin);

        // 绑定租户管理员角色, 否则新租户管理员登录后无任何权限
        SysUserRole ur = new SysUserRole();
        ur.setTenantId(tenantId);
        ur.setUserId(admin.getId());
        ur.setRoleId(tenantAdminRoleId);
        userRoleMapper.insert(ur);
    }

    private SysTenant requireTenant(Long id) {
        SysTenant tenant = tenantMapper.selectById(id);
        if (tenant == null) {
            throw new BizException(ErrorCode.TENANT_NOT_FOUND);
        }
        return tenant;
    }

    private TenantVO toVO(SysTenant tenant) {
        TenantVO vo = new TenantVO();
        vo.setId(tenant.getId());
        vo.setCode(tenant.getCode());
        vo.setName(tenant.getName());
        vo.setPlan(tenant.getPlan());
        vo.setStatus(tenant.getStatus());
        vo.setQuota(tenant.getQuota() == null ? new HashMap<>()
                : JsonUtils.fromJson(tenant.getQuota(), new TypeReference<Map<String, Object>>() {
        }));
        vo.setContact(tenant.getContact());
        vo.setPhone(tenant.getPhone());
        vo.setExpireAt(tenant.getExpireAt());
        vo.setCreatedAt(tenant.getCreatedAt());
        return vo;
    }
}
