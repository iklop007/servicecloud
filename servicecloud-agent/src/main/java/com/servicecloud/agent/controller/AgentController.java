package com.servicecloud.agent.controller;

import com.servicecloud.agent.entity.AgentMessage;
import com.servicecloud.agent.entity.AgentSession;
import com.servicecloud.agent.service.AgentOrchestrator;
import com.servicecloud.common.core.R;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;

@RestController
@RequestMapping("/api/agent")
@RequiredArgsConstructor
public class AgentController {

    private final AgentOrchestrator orchestrator;

    /** 上下文透传执行器(登录态/租户/traceId), 见 InfraConfig */
    @Qualifier("contextExecutor")
    private final Executor contextExecutor;

    /**
     * 对话接口(SSE 流式): 事件序列 meta → intent/thought/tool_call/tool_result → answer(增量) → done
     */
    @PostMapping(value = "/chat", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chat(@RequestBody Map<String, Object> body) {
        SseEmitter emitter = new SseEmitter(120_000L);
        Long sessionId = body.get("sessionId") == null ? null
                : Long.parseLong(String.valueOf(body.get("sessionId")));
        String message = String.valueOf(body.get("message"));
        // 异步执行, 避免阻塞 Tomcat 线程(线程池透传 ThreadLocal 上下文)
        contextExecutor.execute(() -> {
            try {
                orchestrator.chat(emitter, sessionId, message);
                emitter.complete();
            } catch (Exception e) {
                emitter.completeWithError(e);
            }
        });
        return emitter;
    }

    @GetMapping("/sessions")
    public R<List<AgentSession>> sessions() {
        return R.ok(orchestrator.sessions());
    }

    @GetMapping("/sessions/{id}/messages")
    public R<List<AgentMessage>> messages(@PathVariable Long id) {
        return R.ok(orchestrator.messages(id));
    }

    /** 新建工单表单的 AI 分类建议 */
    @PostMapping("/suggest")
    public R<Map<String, String>> suggest(@RequestBody Map<String, String> body) {
        return R.ok(Map.of("category",
                orchestrator.suggestCategory(body.get("title"), body.get("description"))));
    }
}
