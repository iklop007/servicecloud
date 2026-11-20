package com.servicecloud.agent.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.servicecloud.agent.entity.AgentMessage;
import com.servicecloud.agent.entity.AgentSession;
import com.servicecloud.agent.llm.LlmProvider;
import com.servicecloud.agent.mapper.AgentMessageMapper;
import com.servicecloud.agent.mapper.AgentSessionMapper;
import com.servicecloud.agent.tool.AgentTool;
import com.servicecloud.common.context.TenantContext;
import com.servicecloud.common.context.UserContext;
import com.servicecloud.common.core.BizException;
import com.servicecloud.common.core.ErrorCode;
import com.servicecloud.common.spi.SpiLoader;
import com.servicecloud.common.util.JsonUtils;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Agent 编排器: 会话管理 + 工具注册表 + 统一执行入口
 * <p>
 * 架构分层:
 * 前端(SSE) → AgentOrchestrator → LlmProvider(mock/claude) → AgentTool(SPI 插件) → 各业务服务(内部接口)
 * LLM 切换只改配置, 工具新增只加 SPI 实现, 编排逻辑零改动
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AgentOrchestrator {

    private static final String SYSTEM_PROMPT = """
            你是 ServiceCloud 企业服务中台的智能助手, 服务于企业客服/IT 运维人员。
            职责: 查询工单、代创建工单、查看 SLA 概况、检索知识库。
            要求: 回答简洁准确, 涉及工单数据时以工具返回为准, 不编造数据。
            """;

    private final LlmProvider llmProvider;
    private final AgentSessionMapper sessionMapper;
    private final AgentMessageMapper messageMapper;
    private final ApplicationContext applicationContext;

    private final Map<String, AgentTool> toolRegistry = new ConcurrentHashMap<>();

    @PostConstruct
    void initToolRegistry() {
        // SPI 发现实现类 + Spring 解析实例(工具依赖 Feign/Mapper, 不能走 ServiceLoader 无参构造)
        for (Class<? extends AgentTool> implClass : SpiLoader.loadAllClasses(AgentTool.class)) {
            AgentTool tool = applicationContext.getBean(implClass);
            toolRegistry.put(tool.name(), tool);
        }
        log.info("agent tools registered: {}", toolRegistry.keySet());
    }

    /**
     * 对话入口(SSE 流式返回)
     */
    public void chat(SseEmitter emitter, Long sessionId, String userMessage) throws IOException {
        Long userId = UserContext.userIdOrNull();
        Long tenantId = TenantContext.tenantId();
        if (userId == null || tenantId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }

        AgentSession session = resolveSession(sessionId, userId, userMessage);
        saveMessage(session.getId(), "user", userMessage, null, null);
        emitter.send(event("meta", Map.of("sessionId", session.getId(), "llm", llmProvider.name())));

        // 组装最近 10 条历史(多轮记忆)
        List<LlmProvider.HistoryMessage> history = recentHistory(session.getId(), 10);
        List<Map<String, Object>> toolCallLog = new ArrayList<>();
        StringBuilder answer = new StringBuilder();

        llmProvider.chat(
                new LlmProvider.ChatRequest(SYSTEM_PROMPT, history,
                        new ArrayList<>(toolRegistry.values()), userMessage),
                call -> {
                    AgentTool tool = toolRegistry.get(call.name());
                    if (tool == null) {
                        return "未知工具: " + call.name();
                    }
                    try {
                        return tool.execute(call.args(), new AgentTool.ToolContext(tenantId, userId)).content();
                    } catch (Exception e) {
                        log.error("agent tool failed, name={}", call.name(), e);
                        return "工具执行失败: " + e.getMessage();
                    }
                },
                event -> {
                    toolCallLog.add(event);
                    sendSafely(emitter, event(event.get("type").toString(), event));
                },
                chunk -> {
                    answer.append(chunk);
                    sendSafely(emitter, event("answer", Map.of("delta", chunk)));
                });

        saveMessage(session.getId(), "assistant", answer.toString(), null,
                toolCallLog.isEmpty() ? null : JsonUtils.toJson(toolCallLog));
        sendSafely(emitter, event("done", Map.of("sessionId", session.getId())));
    }

    /**
     * 工单分类建议(供新建工单表单的 AI 建议)
     */
    public String suggestCategory(String title, String description) {
        String text = title + " " + (description == null ? "" : description);
        if (text.matches(".*(登录|密码|权限|账号|SSO|sso|认证).*")) {
            return "账号权限";
        }
        if (text.matches(".*(网络|VPN|vpn|WiFi|wifi|连接|连不上|掉线).*")) {
            return "网络问题";
        }
        if (text.matches(".*(打印|电脑|显示器|鼠标|键盘|硬件|设备|机器).*")) {
            return "设备报修";
        }
        if (text.matches(".*(崩溃|宕机|故障|异常|超时|大面积|无法访问|打不开|报错|502|500).*")) {
            return "系统故障";
        }
        if (text.matches(".*(怎么|如何|使用|操作|不会).*")) {
            return "软件使用";
        }
        return "其他";
    }

    public List<AgentSession> sessions() {
        return sessionMapper.selectList(new LambdaQueryWrapper<AgentSession>()
                .orderByDesc(AgentSession::getUpdatedAt));
    }

    public List<AgentMessage> messages(Long sessionId) {
        requireSession(sessionId);
        return messageMapper.selectList(new LambdaQueryWrapper<AgentMessage>()
                .eq(AgentMessage::getSessionId, sessionId)
                .orderByAsc(AgentMessage::getCreatedAt));
    }

    // ---------------- 内部方法 ----------------

    private AgentSession resolveSession(Long sessionId, Long userId, String firstMessage) {
        if (sessionId != null) {
            return requireSession(sessionId);
        }
        AgentSession session = new AgentSession();
        session.setUserId(userId);
        session.setTitle(firstMessage.length() > 20 ? firstMessage.substring(0, 20) : firstMessage);
        session.setStatus("ACTIVE");
        sessionMapper.insert(session);
        return session;
    }

    private AgentSession requireSession(Long sessionId) {
        AgentSession session = sessionMapper.selectById(sessionId);
        if (session == null) {
            throw new BizException(ErrorCode.AGENT_SESSION_NOT_FOUND);
        }
        return session;
    }

    private List<LlmProvider.HistoryMessage> recentHistory(Long sessionId, int limit) {
        List<AgentMessage> list = messageMapper.selectList(new LambdaQueryWrapper<AgentMessage>()
                .eq(AgentMessage::getSessionId, sessionId)
                .orderByDesc(AgentMessage::getCreatedAt)
                .last("LIMIT " + limit));
        List<LlmProvider.HistoryMessage> history = new ArrayList<>();
        for (int i = list.size() - 1; i >= 0; i--) {
            AgentMessage message = list.get(i);
            history.add(new LlmProvider.HistoryMessage(message.getRole(), message.getContent()));
        }
        return history;
    }

    private void saveMessage(Long sessionId, String role, String content, String intent, String toolCalls) {
        AgentMessage message = new AgentMessage();
        message.setSessionId(sessionId);
        message.setRole(role);
        message.setContent(content);
        message.setIntent(intent);
        message.setToolCalls(toolCalls);
        messageMapper.insert(message);
    }

    private void sendSafely(SseEmitter emitter, SseEmitter.SseEventBuilder eventBuilder) {
        try {
            emitter.send(eventBuilder);
        } catch (Exception e) {
            // 客户端断连: 停止推送, 由 done 事件的缺失触发前端兜底刷新
            log.debug("sse send failed, client disconnected");
            throw new RuntimeException(e);
        }
    }

    private SseEmitter.SseEventBuilder event(String name, Object data) {
        return SseEmitter.event().name(name).data(data);
    }
}
