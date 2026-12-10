#!/bin/bash
# 停止全部本地服务
cd "$(dirname "$0")/.."

for port in 8081 8082 8083 8084 8085 9090; do
    pid=$(lsof -nP -iTCP:${port} -sTCP:LISTEN -t 2>/dev/null)
    if [ -n "$pid" ]; then
        kill "$pid" 2>/dev/null && echo "已停止 :${port} (pid ${pid})"
    fi
done
rm -f data/*.pid 2>/dev/null
echo "全部停止"
