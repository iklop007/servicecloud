package com.servicecloud.open.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.servicecloud.common.model.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("open_api_call_log")
public class OpenApiCallLog extends BaseEntity {

    private String appKey;
    private String apiPath;
    private String httpMethod;
    private Integer success;
    private Integer errorCode;
    private String errorMsg;
    private Long costMs;
    private String ip;
}
