#!/bin/bash
# 全量构建: Java 服务 + Go 网关 + 前端
set -e
cd "$(dirname "$0")/.."

echo "==> 构建 Java 服务(全模块 clean install)"
mvn -B clean install -DskipTests

echo "==> 构建 Go 网关"
(cd gateway && GOSUMDB=off go build -o servicecloud-gateway .)

echo "==> 构建前端"
(cd saas-web && [ -d node_modules ] || npm install --no-audit --no-fund && npm run build)

echo "构建完成"
