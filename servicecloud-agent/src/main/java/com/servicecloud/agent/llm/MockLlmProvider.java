package com.servicecloud.agent.llm;

import com.servicecloud.common.util.JsonUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * 规则引擎 LLM(演示/联调环境): 关键词意图识别 + 模板化回答, 流式输出模拟
 * 生产切换 claude(见 {@link ClaudeLlmProvider}), 编排层无感知
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "servicecloud.agent.llm.type", havingValue = "mock", matchIfMissing = true)
public class MockLlmProvider implements LlmProvider {

    @Override
    public String name() {
        return "mock";
    }

    @Override
    public void chat(ChatRequest request, Function<ToolCall, String> toolExecutor,
                     Consumer<Map<String, Object>> event, Consumer<String> chunk) {
        String message = request.userMessage();
        String intent = detectIntent(message);
        event.accept(Map.of("type", "intent", "intent", intent, "confidence", 0.92));

        // 意图 → 工具 → 回答 的规则编排, 对应真实 LLM 的 function calling 路径
        String answer;
        switch (intent) {
            case "TICKET_QUERY" -> {
                Map<String, Object> args = extractQueryArgs(message);
                answer = callTool(toolExecutor, event, "ticket_query", args);
                answer = "已为您查询:\n\n" + answer;
            }
            case "TICKET_CREATE" -> {
                Map<String, Object> args = extractCreateArgs(message);
                answer = callTool(toolExecutor, event, "ticket_create", args);
                answer = "好的, " + answer;
            }
            case "SLA_QUERY" -> {
                answer = callTool(toolExecutor, event, "sla_query", Map.of());
                answer = "为您查询到:\n" + answer;
            }
            case "KNOWLEDGE" -> {
                answer = callTool(toolExecutor, event, "knowledge_search", Map.of("query", message));
            }
            default -> {
                event.accept(Map.of("type", "thought", "text", "理解用户问题, 无需调用工具, 直接回答"));
                answer = "我是企业服务助手, 可以帮您查询/创建工单、查看 SLA 与知识库。\n"
                        + "您可以试试: \"帮我查一下待处理的工单\" 或 \"网络连不上了, 帮我建个工单\"。";
            }
        }
        // 模拟流式输出(真实 LLM 场景为 SSE 增量)
        stream(answer, chunk);
    }

    private String callTool(Function<ToolCall, String> toolExecutor,
                            Consumer<Map<String, Object>> event, String toolName, Map<String, Object> args) {
        event.accept(Map.of("type", "tool_call", "name", toolName, "args", args));
        String result = toolExecutor.apply(new ToolCall(null, toolName, args));
        event.accept(Map.of("type", "tool_result", "name", toolName, "content", result));
        return result;
    }

    private String detectIntent(String message) {
        if (message.matches(".*(查|看|列表|有哪些|多少|待处理|进行中).*(工单|单子).*")
                || message.matches(".*工单.*(查|看|列表).*")) {
            return "TICKET_QUERY";
        }
        if (message.matches(".*(创建|建|提交|报障|报修|提个).*(工单|单子).*")
                || message.matches(".*(帮我|麻烦).*(报障|报修|处理一下).*")) {
            return "TICKET_CREATE";
        }
        if (message.matches(".*(sla|SLA|超时|违约|时效).*")) {
            return "SLA_QUERY";
        }
        if (message.matches(".*(怎么|如何|为什么|密码|登录|VPN|vpn|打印|邮箱|无法|连不上|失败|报错).*")) {
            return "KNOWLEDGE";
        }
        return "CHAT";
    }

    private Map<String, Object> extractQueryArgs(String message) {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("limit", 5);
        if (message.contains("待处理") || message.contains("未处理")) {
            args.put("status", "PENDING");
        } else if (message.contains("处理中") || message.contains("进行中")) {
            args.put("status", "PROCESSING");
        } else if (message.contains("已解决")) {
            args.put("status", "RESOLVED");
        } else if (message.contains("超时")) {
            args.put("keyword", "超时");
        }
        return args;
    }

    private Map<String, Object> extractCreateArgs(String message) {
        Map<String, Object> args = new LinkedHashMap<>();
        // 规则抽取标题与优先级(真实场景由 LLM 结构化抽取)
        String title = message.replaceAll("(请|帮我|麻烦|帮忙)(创建|建|提交|报障|报修)", "").trim();
        title = title.replaceAll("(工单|个单子|一下|吧)$", "").trim();
        if (title.isBlank() || title.length() > 60) {
            title = "用户提交的工单请求";
        }
        args.put("title", title);
        args.put("description", "用户通过智能助手提交: " + message);
        if (message.contains("紧急") || message.contains("着急")) {
            args.put("priority", 0);
        } else if (message.contains("影响业务")) {
            args.put("priority", 1);
        }
        return args;
    }

    private void stream(String answer, Consumer<String> chunk) {
        int step = 6;
        for (int i = 0; i < answer.length(); i += step) {
            chunk.accept(answer.substring(i, Math.min(i + step, answer.length())));
            try {
                Thread.sleep(20);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }
}
