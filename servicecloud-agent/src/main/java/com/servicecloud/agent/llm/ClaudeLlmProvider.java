package com.servicecloud.agent.llm;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.core.JsonValue;
import com.anthropic.models.messages.ContentBlock;
import com.anthropic.models.messages.ContentBlockParam;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.MessageParam;
import com.anthropic.models.messages.ThinkingConfigAdaptive;
import com.anthropic.models.messages.Tool;
import com.anthropic.models.messages.ToolResultBlockParam;
import com.anthropic.models.messages.ToolUseBlock;
import com.anthropic.models.messages.ToolUseBlockParam;
import com.servicecloud.agent.tool.AgentTool;
import com.servicecloud.common.util.JsonUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Claude 官方 SDK 适配器(生产)
 * <p>
 * 手动 agentic loop: create → 检测 tool_use → 执行工具 → 回传 tool_result → 继续,
 * 直到 end_turn; 最终回答经 chunk 回调流式返回(编排层转 SSE)。
 * 需要环境变量 ANTHROPIC_API_KEY(或 ant auth login 的 profile)
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "servicecloud.agent.llm.type", havingValue = "claude")
public class ClaudeLlmProvider implements LlmProvider {

    private static final int MAX_ROUNDS = 4;

    private final AnthropicClient client;

    @Value("${servicecloud.agent.llm.model:claude-opus-5}")
    private String model;

    @Value("${servicecloud.agent.llm.max-tokens:4096}")
    private long maxTokens;

    public ClaudeLlmProvider() {
        this.client = AnthropicOkHttpClient.fromEnv();
    }

    @Override
    public String name() {
        return "claude";
    }

    @Override
    public void chat(ChatRequest request, Function<ToolCall, String> toolExecutor,
                     Consumer<Map<String, Object>> event, Consumer<String> chunk) {
        List<MessageParam> messages = buildHistory(request);

        MessageCreateParams.Builder builder = MessageCreateParams.builder()
                .model(model)
                .maxTokens(maxTokens)
                .thinking(ThinkingConfigAdaptive.builder().build())
                .system(request.system());
        for (AgentTool tool : request.tools()) {
            builder.addTool(toAnthropicTool(tool));
        }
        builder.messages(messages);

        for (int round = 0; round < MAX_ROUNDS; round++) {
            Message response = client.messages().create(builder.build());
            if ("tool_use".equals(String.valueOf(response.stopReason()))) {
                // 回放 assistant 输出(含 tool_use 块)
                List<ContentBlockParam> assistantBlocks = new ArrayList<>();
                List<ToolCall> pendingCalls = new ArrayList<>();
                for (ContentBlock block : response.content()) {
                    if (block.toolUse().isPresent()) {
                        ToolUseBlock toolUse = block.toolUse().get();
                        Map<String, Object> args = JsonUtils.fromJson(
                                String.valueOf(toolUse._input()), new com.fasterxml.jackson.core.type.TypeReference<>() {
                                });
                        pendingCalls.add(new ToolCall(toolUse.id(), toolUse.name(), args));
                        assistantBlocks.add(ContentBlockParam.ofToolUse(
                                ToolUseBlockParam.builder()
                                        .id(toolUse.id())
                                        .name(toolUse.name())
                                        .input(toolUse._input())
                                        .build()));
                    } else if (block.text().isPresent()) {
                        assistantBlocks.add(ContentBlockParam.ofText(
                                com.anthropic.models.messages.TextBlockParam.builder()
                                        .text(block.text().get().text())
                                        .build()));
                    }
                }
                messages.add(MessageParam.builder()
                        .role(MessageParam.Role.ASSISTANT)
                        .contentOfBlockParams(assistantBlocks)
                        .build());

                // 执行全部工具调用, 单条 user 消息回传全部结果(保持并行调用语义)
                List<ContentBlockParam> results = new ArrayList<>();
                for (ToolCall call : pendingCalls) {
                    event.accept(Map.of("type", "tool_call", "name", call.name(), "args", call.args()));
                    String result = toolExecutor.apply(call);
                    event.accept(Map.of("type", "tool_result", "name", call.name(), "content", result));
                    results.add(ContentBlockParam.ofToolResult(
                            ToolResultBlockParam.builder()
                                    .toolUseId(call.id())
                                    .content(result)
                                    .build()));
                }
                messages.add(MessageParam.builder()
                        .role(MessageParam.Role.USER)
                        .contentOfBlockParams(results)
                        .build());
                builder.messages(messages);
                continue;
            }
            // end_turn: 输出最终文本
            for (ContentBlock block : response.content()) {
                if (block.text().isPresent()) {
                    chunk.accept(block.text().get().text());
                }
            }
            return;
        }
        chunk.accept("(工具调用轮次超限, 已停止)");
    }

    private List<MessageParam> buildHistory(ChatRequest request) {
        List<MessageParam> messages = new ArrayList<>();
        // 多轮历史: 最近 10 条
        int from = Math.max(0, request.history().size() - 10);
        for (int i = from; i < request.history().size(); i++) {
            HistoryMessage history = request.history().get(i);
            MessageParam.Role role = "user".equals(history.role())
                    ? MessageParam.Role.USER : MessageParam.Role.ASSISTANT;
            messages.add(MessageParam.builder().role(role).content(history.content()).build());
        }
        messages.add(MessageParam.builder().role(MessageParam.Role.USER).content(request.userMessage()).build());
        return messages;
    }

    /** AgentTool 的 JSON Schema 声明映射为 Claude 工具定义 */
    @SuppressWarnings("unchecked")
    private Tool toAnthropicTool(AgentTool tool) {
        Map<String, Object> schema = tool.inputSchema();
        Map<String, Object> propertiesMap =
                (Map<String, Object>) schema.getOrDefault("properties", Map.of());
        Tool.InputSchema.Properties.Builder propsBuilder = Tool.InputSchema.Properties.builder();
        for (Map.Entry<String, Object> entry : propertiesMap.entrySet()) {
            propsBuilder.putAdditionalProperty(entry.getKey(), JsonValue.from(entry.getValue()));
        }
        List<String> required = (List<String>) schema.getOrDefault("required", List.of());
        return Tool.builder()
                .name(tool.name())
                .description(tool.description())
                .inputSchema(Tool.InputSchema.builder()
                        .properties(propsBuilder.build())
                        .required(required)
                        .build())
                .build();
    }
}
