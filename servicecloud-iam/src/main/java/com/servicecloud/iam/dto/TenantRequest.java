package com.servicecloud.iam.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class TenantRequest {

    @NotBlank(message = "租户编码不能为空")
    @Pattern(regexp = "^[a-z][a-z0-9]{2,31}$", message = "编码需小写字母开头, 3-32位字母数字")
    private String code;

    @NotBlank(message = "企业名称不能为空")
    private String name;

    /** FREE/PRO/ULTIMATE */
    @NotBlank(message = "套餐不能为空")
    private String plan;

    private String contact;
    private String phone;
}
