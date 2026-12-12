package com.servicecloud.agent.tool;

import com.servicecloud.agent.client.TicketClient;
import com.servicecloud.common.spi.Spi;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * SLA 查询工具: 统计当前租户的超时与待处理工单
 */
@Spi("sla_query")
@Component
@RequiredArgsConstructor
public class SlaQueryTool implements AgentTool {

    private final TicketClient ticketClient;

    @Override
    public String name() {
        return "sla_query";
    }

    @Override
    public String description() {
        return "查询当前租户的 SLA 概况: 超时工单数、待处理工单数";
    }

    @Override
    public Map<String, Object> inputSchema() {
        return Map.of("type", "object", "properties", Map.of());
    }

    @Override
    public ToolResult execute(Map<String, Object> args, ToolContext context) {
        try {
            Map<String, Object> stats = ticketClient.stats().getData();
            // Feign 响应经全局 Jackson 配置(Long→String)序列化, 数值以字符串到达
            long breached = Long.parseLong(String.valueOf(stats.getOrDefault("breached", 0)));
            long pending = Long.parseLong(String.valueOf(stats.getOrDefault("pending", 0)));
            long total = Long.parseLong(String.valueOf(stats.getOrDefault("total", 0)));
            return ToolResult.ok(String.format(
                    "当前租户工单概况: 共 %d 单, 待处理 %d 单, SLA 超时 %d 单%s",
                    total, pending, breached,
                    breached > 0 ? ", 建议优先处理超时工单" : ", 暂无超时"));
        } catch (Exception e) {
            return ToolResult.error("SLA 查询失败: " + e.getMessage());
        }
    }
}
