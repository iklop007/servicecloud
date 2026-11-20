package com.servicecloud.agent.tool;

import com.servicecloud.agent.client.TicketClient;
import com.servicecloud.common.spi.Spi;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 工单创建工具: 代用户创建工单(渠道 API, 创建人为助手)
 */
@Spi("ticket_create")
@Component
@RequiredArgsConstructor
public class TicketCreateTool implements AgentTool {

    private final TicketClient ticketClient;

    @Override
    public String name() {
        return "ticket_create";
    }

    @Override
    public String description() {
        return "代用户创建工单, 需要标题与描述, 优先级可选(0-3, 缺省 P2)";
    }

    @Override
    public Map<String, Object> inputSchema() {
        return Map.of(
                "type", "object",
                "properties", Map.of(
                        "title", Map.of("type", "string", "description", "工单标题"),
                        "description", Map.of("type", "string", "description", "问题描述"),
                        "priority", Map.of("type", "integer", "description", "优先级 0-3")),
                "required", java.util.List.of("title", "description"));
    }

    @Override
    public ToolResult execute(Map<String, Object> args, ToolContext context) {
        String title = String.valueOf(args.get("title"));
        String description = args.get("description") == null ? "" : String.valueOf(args.get("description"));
        Integer priority = args.get("priority") == null ? null : ((Number) args.get("priority")).intValue();
        try {
            Long ticketId = ticketClient.create(java.util.Map.of(
                    "title", title, "description", description, "priority", priority == null ? 2 : priority)).getData();
            return ToolResult.ok("工单创建成功, ID: " + ticketId);
        } catch (Exception e) {
            return ToolResult.error("工单创建失败: " + e.getMessage());
        }
    }
}
