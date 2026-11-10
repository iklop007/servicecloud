package com.servicecloud.open.client;

import com.servicecloud.common.core.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.Map;

/**
 * iam 内部接口客户端: 读取租户 apiQps 配额
 */
@FeignClient(name = "servicecloud-iam", url = "${servicecloud.services.iam.url:}", contextId = "iam")
public interface IamClient {

    @GetMapping("/internal/tenants/{tenantId}/quota")
    R<Map<String, Long>> quota(@PathVariable("tenantId") Long tenantId);
}
