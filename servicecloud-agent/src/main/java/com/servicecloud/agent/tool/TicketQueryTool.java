package com.servicecloud.agent.tool;

import com.servicecloud.agent.client.TicketClient;
import com.servicecloud.common.core.PageResult;
import com.servicecloud.common.spi.Spi;
import com.servicecloud.agent.vo.AgentTicketVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 工单查询工具: 按条件查询当前租户工单
 */
@Spi("ticket_query")
@Component
@RequiredArgsConstructor
public class TicketQueryTool implements AgentTool {

    private final TicketClient ticketClient;

    @Override
    public String name() {
        return "ticket_query";
    }

    @Override
    public String description() {
        return "查询当前租户的工单列表, 支持按状态/关键词过滤";
    }

    @Override
    public Map<String, Object> inputSchema() {
        return Map.of(
                "type", "object",
                "properties", Map.of(
                        "status", Map.of("type", "string", "description", "工单状态: PENDING/PROCESSING/RESOLVED/CLOSED"),
                        "keyword", Map.of("type", "string", "description", "标题关键词"),
                        "limit", Map.of("type", "integer", "description", "返回条数, 默认 5")),
                "required", java.util.List.of());
    }

    @Override
    public ToolResult execute(Map<String, Object> args, ToolContext context) {
        String status = args.get("status") == null ? "" : String.valueOf(args.get("status"));
        String keyword = args.get("keyword") == null ? "" : String.valueOf(args.get("keyword"));
        long limit = args.get("limit") == null ? 5 : ((Number) args.get("limit")).longValue();

        var response = ticketClient.page(status, keyword, 1, limit);
        PageResult<AgentTicketVO> page = response == null ? null : response.getData();
        if (page == null || page.getRecords() == null || page.getRecords().isEmpty()) {
            return ToolResult.ok("未找到符合条件的工单");
        }
        StringBuilder sb = new StringBuilder("共 ").append(page.getTotal()).append(" 条工单:\n");
        for (AgentTicketVO ticket : page.getRecords()) {
            sb.append("- [").append(ticket.getNo()).append("] ").append(ticket.getTitle())
                    .append(" (").append(ticket.getStatus()).append(", ")
                    .append("P").append(ticket.getPriority()).append(")\n");
        }
        return ToolResult.ok(sb.toString());
    }
}
