-- 统一身份与租户服务表结构
-- 说明: 各服务共享同一物理库(一期设计), 按前缀隔离业务域;
-- 拆分独立库的演进方案见 docs/01-architecture.md

CREATE TABLE IF NOT EXISTS sys_tenant (
    id BIGINT NOT NULL PRIMARY KEY COMMENT '租户ID',
    tenant_id BIGINT NOT NULL COMMENT '冗余自身ID, 便于平台视角检索',
    code VARCHAR(64) NOT NULL COMMENT '租户编码, 登录域标识',
    name VARCHAR(128) NOT NULL COMMENT '企业名称',
    plan VARCHAR(32) NOT NULL DEFAULT 'FREE' COMMENT '套餐: FREE/PRO/ULTIMATE',
    status TINYINT NOT NULL DEFAULT 1 COMMENT '状态: 1启用 0停用',
    quota TEXT COMMENT '配额JSON, 如 {"maxUsers":50,"maxTickets":2000,"apiQps":50}',
    contact VARCHAR(64) COMMENT '联系人',
    phone VARCHAR(32) COMMENT '联系电话',
    expire_at DATETIME COMMENT '到期时间',
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    deleted TINYINT NOT NULL DEFAULT 0,
    UNIQUE KEY uk_tenant_code (code),
    KEY idx_tenant_id (tenant_id)
) COMMENT='租户表';

CREATE TABLE IF NOT EXISTS sys_user (
    id BIGINT NOT NULL PRIMARY KEY,
    tenant_id BIGINT NOT NULL COMMENT '所属租户, 0为平台账号',
    account VARCHAR(64) NOT NULL COMMENT '登录账号, 全局唯一',
    password VARCHAR(128) NOT NULL COMMENT 'BCrypt',
    name VARCHAR(64) NOT NULL COMMENT '姓名',
    phone VARCHAR(32),
    status TINYINT NOT NULL DEFAULT 1 COMMENT '状态: 1启用 0禁用',
    last_login_at DATETIME COMMENT '最近登录时间',
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    deleted TINYINT NOT NULL DEFAULT 0,
    UNIQUE KEY uk_account (account),
    KEY idx_tenant_id (tenant_id)
) COMMENT='用户表';

CREATE TABLE IF NOT EXISTS sys_role (
    id BIGINT NOT NULL PRIMARY KEY,
    tenant_id BIGINT NOT NULL COMMENT '所属租户, 0为平台角色',
    code VARCHAR(64) NOT NULL COMMENT '角色编码: PLATFORM_ADMIN/TENANT_ADMIN/MANAGER/AGENT',
    name VARCHAR(64) NOT NULL,
    description VARCHAR(255),
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    deleted TINYINT NOT NULL DEFAULT 0,
    UNIQUE KEY uk_tenant_role (tenant_id, code)
) COMMENT='角色表';

CREATE TABLE IF NOT EXISTS sys_user_role (
    id BIGINT NOT NULL PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    deleted TINYINT NOT NULL DEFAULT 0,
    KEY idx_user (user_id),
    KEY idx_role (role_id)
) COMMENT='用户角色关联表';

CREATE TABLE IF NOT EXISTS sys_login_log (
    id BIGINT NOT NULL PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    user_id BIGINT,
    account VARCHAR(64) NOT NULL,
    ip VARCHAR(64),
    success TINYINT NOT NULL,
    msg VARCHAR(255),
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    deleted TINYINT NOT NULL DEFAULT 0,
    KEY idx_account (account),
    KEY idx_tenant_created (tenant_id, created_at)
) COMMENT='登录日志';

-- 操作审计日志(全服务共享, 其余服务的 migration 中同样以 IF NOT EXISTS 创建)
CREATE TABLE IF NOT EXISTS sys_audit_log (
    id BIGINT NOT NULL PRIMARY KEY,
    tenant_id BIGINT COMMENT '租户ID, 平台操作为NULL',
    user_id BIGINT,
    user_name VARCHAR(64),
    action VARCHAR(64) NOT NULL,
    description VARCHAR(255),
    method VARCHAR(255),
    request_uri VARCHAR(255),
    http_method VARCHAR(16),
    params TEXT,
    success TINYINT NOT NULL DEFAULT 1,
    error_msg VARCHAR(512),
    ip VARCHAR(64),
    cost_ms BIGINT,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    deleted TINYINT NOT NULL DEFAULT 0,
    KEY idx_tenant_created (tenant_id, created_at),
    KEY idx_user (user_id)
) COMMENT='操作审计日志';

-- 分布式调度 Leader 选举锁(共享表)
CREATE TABLE IF NOT EXISTS sys_leader_lock (
    lock_key VARCHAR(128) NOT NULL PRIMARY KEY,
    holder VARCHAR(64) NOT NULL,
    expire_at DATETIME NOT NULL,
    KEY idx_expire (expire_at)
) COMMENT='Leader选举锁';
