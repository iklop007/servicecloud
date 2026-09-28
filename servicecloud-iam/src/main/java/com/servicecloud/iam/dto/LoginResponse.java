package com.servicecloud.iam.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoginResponse {

    private String token;
    private Long userId;
    private Long tenantId;
    private String account;
    private String name;
    private String tenantName;
    private List<String> roles;
    private boolean platformAdmin;
}
