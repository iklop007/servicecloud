package com.servicecloud.agent.llm;

import com.servicecloud.agent.tool.AgentTool;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * LLM 适配器抽象: mock(规则引擎, 本地可跑) / claude(Claude API, 生产)
 * 切换配置 servicecloud.agent.llm.type, 编排层无感知
 */
public interface LlmProvider {

    String name();

    /**
     * 多轮对话
     *
     * @param request      对话上下文
     * @param toolExecutor 工具执行回调(由编排层提供, 供 LLM function calling)
     * @param event        过程事件回调(thought/tool_call/tool_result, 用于 SSE 透出)
     * @param chunk        回答文本流式回调
     */
    void chat(ChatRequest request, Function<ToolCall, String> toolExecutor,
              Consumer<Map<String, Object>> event, Consumer<String> chunk);

    record ChatRequest(String system, List<HistoryMessage> history,
                       List<AgentTool> tools, String userMessage) {
    }

    record HistoryMessage(String role, String content) {
    }

    /**
     * @param id   LLM 侧的工具调用 ID(claude 模式下用于回传 tool_result; mock 模式下为 null)
     */
    record ToolCall(String id, String name, Map<String, Object> args) {
    }
}
