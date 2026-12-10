# AI Agent 现状与演进路线

> 记录人: liuzc | 最后更新: 2026-12-11 | 服务: servicecloud-agent

## 1. 现状(1.3.0)

```
前端(SSE) → AgentOrchestrator(会话/历史/工具注册表)
              ├── LlmProvider(mock 规则引擎 | claude 官方SDK)     ← 配置切换
              └── AgentTool × N(SPI 插件: 工单查询/创建/SLA/知识库) ← 新增零改动
```

- **编排**: 意图路由 → 工具调用 → 流式回答, 全事件(meta/intent/tool_call/tool_result/answer/done)SSE 透出
- **工具插件**: SPI 发现 + Spring 注入, inputSchema 即 LLM 工具声明(双用途)
- **会话记忆**: 会话/消息落库, 近 10 轮历史注入; 租户隔离
- **双适配器**: mock 离线可跑(演示/联调); claude(官方 SDK, 手动 agentic loop, tool_use/tool_result 回传)
- **业务融入**: 工单分类建议(新建表单)、代建工单、SLA 播报

## 2. 演进路线

### 二期: 真实 LLM 全量替换 mock(近期)

- Claude 适配器已就绪(`agent.llm.type=claude` + ANTHROPIC_API_KEY), 上线前需:
  - 意图分类提示词与工具描述评测集(准确率基线)
  - 工具调用结果截断策略(长列表/大文本入上下文成本)
  - 流式超时与用户中断处理(emitter 断连停止 LLM 调用, 避免费用泄漏)
- 知识库向量化: 关键词打分 → 向量检索(嵌入 + pgvector/Milvus), 检索质量是客服场景天花板

### 三期: 多 Agent 与自主决策

- 工单自动分诊 Agent: 创建时自动分类/优先级建议/相似工单关联(内部语义搜索)
- 坐席副驾 Agent: 回复建议、知识库引用、SLA 风险提示(读上下文, 不自动执行写操作)
- 权限模型: 工具级授权(角色 × 工具), 写操作二次确认; 全量工具调用审计

### 四期: 协议化与评测体系

- MCP 接入外部工具(ITSM/监控系统), Agent 成为服务编排入口
- 评测: 工具调用准确率/任务完成率/回复质量(离线评测集 + 线上抽样), 灰度发布

## 3. 工程要点

- **上下文透传**: 异步线程必须走 contextExecutor(TaskDecorator), 否则 ThreadLocal 丢失
  导致鉴权失败——已在 SSE 场景踩坑修复
- **费用控制**: max_tokens 上限、单会话轮次上限、组织级日配额(与租户配额体系打通)
- **可观测**: 工具调用全事件落库(agent_message.tool_calls), 与 traceId 串联;
  LLM 调用耗时/失败率接入 Prometheus
