-- 工作流引擎表结构(共享库一期: DDL 统一由 iam 服务管理)

CREATE TABLE IF NOT EXISTS wf_definition (
    id BIGINT NOT NULL PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    code VARCHAR(64) NOT NULL COMMENT '流程编码, 租户内唯一',
    name VARCHAR(128) NOT NULL,
    version INT NOT NULL DEFAULT 1,
    status VARCHAR(16) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/PUBLISHED/DISABLED',
    description VARCHAR(255),
    definition_json TEXT NOT NULL COMMENT '流程定义 DSL(JSON)',
    published_at DATETIME,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    deleted TINYINT NOT NULL DEFAULT 0,
    UNIQUE KEY uk_tenant_code (tenant_id, code),
    KEY idx_tenant_status (tenant_id, status)
) COMMENT='流程定义';

CREATE TABLE IF NOT EXISTS wf_instance (
    id BIGINT NOT NULL PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    definition_id BIGINT NOT NULL,
    definition_name VARCHAR(128),
    definition_version INT,
    biz_type VARCHAR(32) NOT NULL COMMENT '业务类型: TICKET',
    biz_id BIGINT NOT NULL COMMENT '业务主键',
    biz_no VARCHAR(64) COMMENT '业务单号',
    summary VARCHAR(255),
    status VARCHAR(16) NOT NULL DEFAULT 'RUNNING' COMMENT 'RUNNING/APPROVED/REJECTED',
    current_node_id VARCHAR(64),
    current_node_name VARCHAR(64),
    finished_at DATETIME,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    deleted TINYINT NOT NULL DEFAULT 0,
    UNIQUE KEY uk_biz (tenant_id, biz_type, biz_id),
    KEY idx_tenant_status (tenant_id, status)
) COMMENT='流程实例';

CREATE TABLE IF NOT EXISTS wf_task (
    id BIGINT NOT NULL PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    instance_id BIGINT NOT NULL,
    node_id VARCHAR(64) NOT NULL,
    node_name VARCHAR(64),
    approver_id BIGINT NOT NULL,
    approver_name VARCHAR(64),
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/APPROVED/REJECTED',
    comment VARCHAR(512),
    handled_by_id BIGINT,
    handled_by_name VARCHAR(64),
    handled_at DATETIME,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    deleted TINYINT NOT NULL DEFAULT 0,
    KEY idx_approver (approver_id, status),
    KEY idx_instance (instance_id),
    KEY idx_remind (status, created_at)
) COMMENT='审批任务';

CREATE TABLE IF NOT EXISTS wf_node_history (
    id BIGINT NOT NULL PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    instance_id BIGINT NOT NULL,
    node_id VARCHAR(64) NOT NULL,
    node_name VARCHAR(64),
    node_type VARCHAR(16) NOT NULL COMMENT 'start/approval/notify/end',
    status VARCHAR(16) NOT NULL DEFAULT 'COMPLETED' COMMENT 'ACTIVE/COMPLETED/REJECTED/SKIPPED',
    executor_id BIGINT,
    executor_name VARCHAR(64),
    comment VARCHAR(512),
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    deleted TINYINT NOT NULL DEFAULT 0,
    KEY idx_instance (instance_id, created_at)
) COMMENT='节点执行历史';
