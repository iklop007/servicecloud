package com.servicecloud.iam.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.servicecloud.common.model.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_tenant")
public class SysTenant extends BaseEntity {

    private String code;
    private String name;
    /** FREE/PRO/ULTIMATE */
    private String plan;
    /** 1 启用 0 停用 */
    private Integer status;
    /** 配额 JSON */
    private String quota;
    private String contact;
    private String phone;
    private LocalDateTime expireAt;
}
