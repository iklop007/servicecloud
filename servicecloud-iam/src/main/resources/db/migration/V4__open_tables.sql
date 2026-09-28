-- 开放平台表结构(共享库一期: DDL 统一由 iam 服务管理)

CREATE TABLE IF NOT EXISTS open_app (
    id BIGINT NOT NULL PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    name VARCHAR(128) NOT NULL COMMENT '应用名称',
    app_key VARCHAR(64) NOT NULL COMMENT '应用标识(公开)',
    app_secret VARCHAR(256) NOT NULL COMMENT '应用密钥(AES 加密存储)',
    status TINYINT NOT NULL DEFAULT 1 COMMENT '1启用 0禁用',
    description VARCHAR(255),
    daily_quota BIGINT NOT NULL DEFAULT 10000 COMMENT '日调用配额',
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    deleted TINYINT NOT NULL DEFAULT 0,
    UNIQUE KEY uk_app_key (app_key),
    KEY idx_tenant (tenant_id)
) COMMENT='开放平台应用';

CREATE TABLE IF NOT EXISTS open_api_call_log (
    id BIGINT NOT NULL PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    app_key VARCHAR(64) NOT NULL,
    api_path VARCHAR(255) NOT NULL,
    http_method VARCHAR(16),
    success TINYINT NOT NULL DEFAULT 1,
    error_code INT,
    error_msg VARCHAR(255),
    cost_ms BIGINT,
    ip VARCHAR(64),
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    deleted TINYINT NOT NULL DEFAULT 0,
    KEY idx_app_time (app_key, created_at),
    KEY idx_tenant (tenant_id)
) COMMENT='开放API调用日志';
