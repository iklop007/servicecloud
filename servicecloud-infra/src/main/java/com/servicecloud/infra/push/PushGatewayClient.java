package com.servicecloud.infra.push;

import com.servicecloud.common.context.Constants;
import com.servicecloud.infra.config.InfraProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.client.RestClient;

import java.util.Map;

/**
 * 实时推送客户端: 业务事件(工单变更、审批提醒等)经 Go 网关推送到浏览器
 * <p>
 * 本地模式: HTTP 直推网关(网关再扇出到 WebSocket 连接)
 * 生产模式: 改为 Redis Pub/Sub(网关订阅), 业务侧只 publish 不关心连接
 */
@Slf4j
public class PushGatewayClient {

    private final InfraProperties.Push push;
    private final String internalToken;
    private final RestClient restClient;

    public PushGatewayClient(InfraProperties.Push push, String internalToken, RestClient restClient) {
        this.push = push;
        this.internalToken = internalToken;
        this.restClient = restClient;
    }

    /**
     * @param channel  推送通道, 网关按通道匹配订阅的 WebSocket 连接
     *                 约定: tenant:{tenantId} 租户广播, tenant:{tenantId}:user:{userId} 定向推送
     * @param type     事件类型, 如 ticket.updated / workflow.remind
     * @param data     事件数据
     */
    public void push(String channel, String type, Object data) {
        if (!push.isEnabled()) {
            return;
        }
        try {
            restClient.post()
                    .uri(push.getUrl() + "/internal/push")
                    .header(Constants.HEADER_INTERNAL_TOKEN, internalToken)
                    .header("Content-Type", "application/json")
                    .body(Map.of("channel", channel, "type", type, "data", data == null ? Map.of() : data))
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception e) {
            // 推送失败不阻断业务主流程, 网关不可用时降级为轮询(前端 30s 刷新兜底)
            log.warn("push failed, channel={}, type={}, err={}", channel, type, e.getMessage());
        }
    }
}
