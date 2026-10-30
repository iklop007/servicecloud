package com.servicecloud.workflow.client;

import com.servicecloud.common.core.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;
import java.util.Map;

/**
 * iam 服务客户端: 按角色解析审批人
 */
@FeignClient(name = "servicecloud-iam", url = "${servicecloud.services.iam.url:}", contextId = "iam")
public interface IamClient {

    @GetMapping("/internal/users/role/{roleCode}")
    R<List<Map<String, Object>>> usersByRole(@PathVariable("roleCode") String roleCode);
}
