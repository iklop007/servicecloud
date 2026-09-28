package com.servicecloud.iam.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.servicecloud.common.model.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_user")
public class SysUser extends BaseEntity {

    private String account;
    private String password;
    private String name;
    private String phone;
    /** 1 启用 0 禁用 */
    private Integer status;
    private LocalDateTime lastLoginAt;
}
