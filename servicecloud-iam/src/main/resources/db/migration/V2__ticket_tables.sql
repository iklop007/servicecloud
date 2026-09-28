-- 工单中心表结构(共享库一期: DDL 统一由 iam 服务管理, 拆库后随 ticket 服务迁出)

CREATE TABLE IF NOT EXISTS ticket (
    id BIGINT NOT NULL PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    no VARCHAR(32) NOT NULL COMMENT '工单号, 如 T20261212-0001',
    title VARCHAR(255) NOT NULL,
    description TEXT,
    category_id BIGINT,
    category_name VARCHAR(64),
    priority TINYINT NOT NULL DEFAULT 2 COMMENT '优先级: 0=P0 1=P1 2=P2 3=P3',
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/APPROVING/PROCESSING/RESOLVED/CLOSED',
    sla_breached TINYINT NOT NULL DEFAULT 0 COMMENT 'SLA是否已超时',
    respond_due_at DATETIME COMMENT '响应时限',
    resolve_due_at DATETIME COMMENT '解决时限',
    responded_at DATETIME COMMENT '首次响应时间',
    resolved_at DATETIME COMMENT '解决时间',
    assignee_id BIGINT,
    assignee_name VARCHAR(64),
    creator_id BIGINT,
    creator_name VARCHAR(64),
    channel VARCHAR(16) NOT NULL DEFAULT 'WEB' COMMENT '来源: WEB/API/AGENT',
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    deleted TINYINT NOT NULL DEFAULT 0,
    UNIQUE KEY uk_no (no),
    KEY idx_tenant_status (tenant_id, status),
    KEY idx_tenant_priority (tenant_id, priority),
    KEY idx_tenant_created (tenant_id, created_at),
    KEY idx_assignee (assignee_id),
    KEY idx_sla_scan (tenant_id, status, sla_breached)
) COMMENT='工单表';

CREATE TABLE IF NOT EXISTS ticket_category (
    id BIGINT NOT NULL PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    name VARCHAR(64) NOT NULL,
    default_priority TINYINT NOT NULL DEFAULT 2,
    sort INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    deleted TINYINT NOT NULL DEFAULT 0,
    UNIQUE KEY uk_tenant_name (tenant_id, name)
) COMMENT='工单分类';

CREATE TABLE IF NOT EXISTS ticket_comment (
    id BIGINT NOT NULL PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    ticket_id BIGINT NOT NULL,
    user_id BIGINT,
    user_name VARCHAR(64),
    content TEXT NOT NULL,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    deleted TINYINT NOT NULL DEFAULT 0,
    KEY idx_ticket (ticket_id, created_at)
) COMMENT='工单评论';

CREATE TABLE IF NOT EXISTS ticket_log (
    id BIGINT NOT NULL PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    ticket_id BIGINT NOT NULL,
    action VARCHAR(32) NOT NULL COMMENT 'CREATE/ASSIGN/RESOLVE/...',
    from_status VARCHAR(16),
    to_status VARCHAR(16),
    operator_id BIGINT,
    operator_name VARCHAR(64),
    content VARCHAR(512),
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    deleted TINYINT NOT NULL DEFAULT 0,
    KEY idx_ticket (ticket_id, created_at)
) COMMENT='工单流转日志(时间线)';
