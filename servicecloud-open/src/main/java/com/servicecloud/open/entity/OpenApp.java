package com.servicecloud.open.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.servicecloud.common.model.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("open_app")
public class OpenApp extends BaseEntity {

    private String name;
    /** 应用标识(公开) */
    private String appKey;
    /** 应用密钥(AES 加密存储, 仅创建时明文返回一次) */
    private String appSecret;
    /** 1 启用 0 禁用 */
    private Integer status;
    private String description;
    /** 日调用配额 */
    private Long dailyQuota;
}
