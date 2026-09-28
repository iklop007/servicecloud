package com.servicecloud.iam.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.List;

@Data
public class UserRequest {

    @NotBlank(message = "账号不能为空")
    private String account;

    @NotBlank(message = "姓名不能为空")
    private String name;

    private String phone;
    private String password;
    /** 1 启用 0 禁用(仅更新时使用) */
    private Integer status;
    /** 角色编码列表 */
    private List<String> roles;
}
