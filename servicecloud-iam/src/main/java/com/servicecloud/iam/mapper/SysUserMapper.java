package com.servicecloud.iam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.servicecloud.iam.entity.SysUser;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface SysUserMapper extends BaseMapper<SysUser> {

    /**
     * 登录查询: 不带租户条件(登录时租户上下文尚未建立, 账号全局唯一)
     * 其余场景的查询一律走多租户拦截器自动过滤
     */
    @Select("SELECT * FROM sys_user WHERE account = #{account} AND deleted = 0")
    SysUser selectByAccount(@Param("account") String account);

    /** 按角色查启用的用户(供 workflow 解析审批人) */
    @Select("""
            SELECT u.id, u.name FROM sys_user u
            JOIN sys_user_role ur ON ur.user_id = u.id AND ur.deleted = 0
            JOIN sys_role r ON r.id = ur.role_id AND r.deleted = 0
            WHERE r.code = #{roleCode} AND u.deleted = 0 AND u.status = 1
            """)
    List<java.util.Map<String, Object>> selectByRoleCode(@Param("roleCode") String roleCode);
}
