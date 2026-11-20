package com.servicecloud.agent.tool;

import java.util.Map;

/**
 * Agent 工具插件接口: 通过 SPI(ServiceLoader + @Spi)注册, 新增工具无需改动编排代码
 * <p>
 * 演进方向(见 docs/04-ai-agent-roadmap.md):
 * - 二期接入真实 LLM function calling, inputSchema 直接映射为 LLM 工具声明
 * - 三期对接 MCP, 外部工具协议化接入
 */
public interface AgentTool {

    String name();

    String description();

    /** JSON Schema 结构(Map 形式), 用于 LLM 工具声明 */
    Map<String, Object> inputSchema();

    ToolResult execute(Map<String, Object> args, ToolContext context);

    record ToolContext(Long tenantId, Long userId) {
    }

    record ToolResult(boolean success, String content) {
        public static ToolResult ok(String content) {
            return new ToolResult(true, content);
        }

        public static ToolResult error(String message) {
            return new ToolResult(false, message);
        }
    }
}
