-- AI 智能助手表结构(共享库一期: DDL 统一由 iam 服务管理)

CREATE TABLE IF NOT EXISTS agent_session (
    id BIGINT NOT NULL PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    title VARCHAR(128) COMMENT '会话标题(首条消息截取)',
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/CLOSED',
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    deleted TINYINT NOT NULL DEFAULT 0,
    KEY idx_user (user_id, updated_at),
    KEY idx_tenant (tenant_id)
) COMMENT='Agent 会话';

CREATE TABLE IF NOT EXISTS agent_message (
    id BIGINT NOT NULL PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    session_id BIGINT NOT NULL,
    role VARCHAR(16) NOT NULL COMMENT 'user/assistant/tool',
    content TEXT,
    intent VARCHAR(32) COMMENT '意图分类结果',
    tool_calls TEXT COMMENT '工具调用记录(JSON数组)',
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    deleted TINYINT NOT NULL DEFAULT 0,
    KEY idx_session (session_id, created_at)
) COMMENT='Agent 消息';

CREATE TABLE IF NOT EXISTS agent_knowledge (
    id BIGINT NOT NULL PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    category VARCHAR(64) COMMENT '知识分类',
    title VARCHAR(255) NOT NULL,
    content TEXT NOT NULL,
    keywords VARCHAR(512) COMMENT '检索关键词, 逗号分隔',
    status TINYINT NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    deleted TINYINT NOT NULL DEFAULT 0,
    KEY idx_tenant_category (tenant_id, category)
) COMMENT='Agent 知识库(一期为规则检索, 二期向量化)';
