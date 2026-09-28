package com.servicecloud.iam.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.Map;

@Data
public class TenantVO {

    private Long id;
    private String code;
    private String name;
    private String plan;
    private Integer status;
    private Map<String, Object> quota;
    private String contact;
    private String phone;
    private LocalDateTime expireAt;
    private LocalDateTime createdAt;
}
