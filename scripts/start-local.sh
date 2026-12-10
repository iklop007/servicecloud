#!/bin/bash
# 本地启动全部服务(按依赖顺序), 日志在 data/logs/
# 前置: MySQL/Redis 已启动(见 scripts/mysql-init.sql)
set -e
cd "$(dirname "$0")/.."
mkdir -p data/logs

wait_up() {
    local port=$1 name=$2
    for i in $(seq 1 60); do
        if curl -s -m 2 "http://127.0.0.1:${port}/actuator/health" 2>/dev/null | grep -q '"UP"'; then
            echo "  [OK] ${name} (:${port}) 已就绪"
            return 0
        fi
        sleep 2
    done
    echo "  [FAIL] ${name} 启动超时, 查看 data/logs/${name}.log"
    return 1
}

start() {
    local name=$1 port=$2
    : > "data/logs/${name}.log"
    nohup java -jar "servicecloud-${name}/target/servicecloud-${name}-1.3.0-SNAPSHOT.jar" \
        > "data/logs/${name}.log" 2>&1 &
    echo $! > "data/${name}.pid"
    echo "  [启动] ${name} → :${port} (pid $(cat data/${name}.pid))"
}

echo "==> 启动 iam(先行, Flyway DDL 管理)"
start iam 8081
wait_up 8081 iam || exit 1

for svc in ticket:8082 workflow:8083 open:8084 agent:8085; do
    name="${svc%%:*}"
    port="${svc##*:}"
    start "$name" "$port"
done
wait_up 8082 ticket || exit 1
wait_up 8083 workflow || exit 1
wait_up 8084 open || exit 1
wait_up 8085 agent || exit 1

echo "==> 启动 Go 网关"
: > data/logs/gateway.log
nohup ./gateway/servicecloud-gateway > data/logs/gateway.log 2>&1 &
echo $! > data/gateway.pid
for i in $(seq 1 30); do
    if curl -s -m 2 http://127.0.0.1:9090/healthz 2>/dev/null | grep -q ok; then
        echo "  [OK] gateway (:9090) 已就绪"
        break
    fi
    sleep 1
done

echo ""
echo "全部就绪: http://localhost:9090 (前端) | 演示账号见 README"
