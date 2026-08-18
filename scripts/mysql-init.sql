-- ServiceCloud 本地开发环境初始化
-- 用法: mysql -uroot -p < scripts/mysql-init.sql
-- 生产环境由 DBA 统一管控，本地仅创建开发库与专用账号
CREATE DATABASE IF NOT EXISTS servicecloud DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
CREATE USER IF NOT EXISTS 'servicecloud'@'localhost' IDENTIFIED BY 'ServiceCloud@2026';
CREATE USER IF NOT EXISTS 'servicecloud'@'127.0.0.1' IDENTIFIED BY 'ServiceCloud@2026';
GRANT ALL PRIVILEGES ON servicecloud.* TO 'servicecloud'@'localhost';
GRANT ALL PRIVILEGES ON servicecloud.* TO 'servicecloud'@'127.0.0.1';
FLUSH PRIVILEGES;
