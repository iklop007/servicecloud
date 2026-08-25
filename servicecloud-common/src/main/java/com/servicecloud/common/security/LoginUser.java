package com.servicecloud.common.security;

import com.servicecloud.common.context.Constants;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoginUser {

    private Long userId;
    private Long tenantId;
    private String account;
    private String userName;
    private List<String> roles;

    public boolean isPlatformAdmin() {
        return tenantId != null && tenantId == Constants.PLATFORM_TENANT_ID;
    }

    public boolean hasRole(String role) {
        return roles != null && roles.contains(role);
    }
}
