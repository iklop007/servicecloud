#!/bin/bash
# 冒烟自检: 覆盖登录/多租户/工单/审批流/开放API/Agent 全链路
# 前置: start-local.sh 已执行
set -e
cd "$(dirname "$0")/.."
BASE=http://127.0.0.1:9090
PASS=0
FAIL=0

check() {
    local name=$1 ok=$2
    if [ "$ok" = "0" ]; then PASS=$((PASS+1)); echo "  [PASS] $name"
    else FAIL=$((FAIL+1)); echo "  [FAIL] $name"; fi
}

echo "==> 1. 登录与多租户"
ADMIN_TOKEN=$(curl -s -X POST $BASE/api/auth/login -H 'Content-Type: application/json' \
    -d '{"account":"admin","password":"Admin@123"}' | python3 -c "import sys,json;print(json.load(sys.stdin).get('data',{}).get('token',''))")
check "平台管理员登录" $([ -n "$ADMIN_TOKEN" ]; echo $?)

WW_TOKEN=$(curl -s -X POST $BASE/api/auth/login -H 'Content-Type: application/json' \
    -d '{"account":"wangwei","password":"Admin@123"}' | python3 -c "import sys,json;print(json.load(sys.stdin).get('data',{}).get('token',''))")
check "租户用户登录" $([ -n "$WW_TOKEN" ]; echo $?)

TENANT_COUNT=$(curl -s "$BASE/api/tenants" -H "Authorization: Bearer $ADMIN_TOKEN" \
    | python3 -c "import sys,json;print(json.load(sys.stdin).get('data',{}).get('total',0))")
check "平台视角租户列表(≥2)" $([ "$TENANT_COUNT" -ge 2 ]; echo $?)

USER_COUNT=$(curl -s "$BASE/api/users?size=50" -H "Authorization: Bearer $WW_TOKEN" \
    | python3 -c "import sys,json;print(json.load(sys.stdin).get('data',{}).get('total',0))")
check "租户用户列表(星云科技≥4)" $([ "$USER_COUNT" -ge 4 ]; echo $?)

echo "==> 2. 工单与审批流"
TID=$(curl -s -X POST $BASE/api/tickets -H "Authorization: Bearer $WW_TOKEN" \
    -H 'Content-Type: application/json' -H "Idempotency-Key: smoke-$(date +%s)" \
    -d '{"title":"冒烟测试: 数据库连接池告警","description":"自动冒烟","priority":0}' \
    | python3 -c "import sys,json;print(json.load(sys.stdin).get('data',''))")
check "P0 工单创建" $([ -n "$TID" ]; echo $?)

STATUS=$(curl -s "$BASE/api/tickets/$TID" -H "Authorization: Bearer $WW_TOKEN" \
    | python3 -c "import sys,json;print(json.load(sys.stdin).get('data',{}).get('status',''))")
check "P0 自动进入审批中" $([ "$STATUS" = "APPROVING" ]; echo $?)

ZM_TOKEN=$(curl -s -X POST $BASE/api/auth/login -H 'Content-Type: application/json' \
    -d '{"account":"zhangming","password":"Admin@123"}' | python3 -c "import sys,json;print(json.load(sys.stdin).get('data',{}).get('token',''))")
TASK_ID=$(curl -s "$BASE/api/workflow/tasks/my" -H "Authorization: Bearer $ZM_TOKEN" \
    | python3 -c "import sys,json;d=json.load(sys.stdin).get('data',[]);print(d[0]['id'] if d else '')")
check "审批任务生成" $([ -n "$TASK_ID" ]; echo $?)

curl -s -X POST "$BASE/api/workflow/tasks/$TASK_ID/approve" -H "Authorization: Bearer $ZM_TOKEN" \
    -H 'Content-Type: application/json' -d '{"comment":"冒烟通过"}' > /dev/null
STATUS2=$(curl -s "$BASE/api/tickets/$TID" -H "Authorization: Bearer $WW_TOKEN" \
    | python3 -c "import sys,json;print(json.load(sys.stdin).get('data',{}).get('status',''))")
check "审批通过后转处理中" $([ "$STATUS2" = "PROCESSING" ]; echo $?)

echo "==> 3. 开放平台签名调用"
TS=$(date +%s)000
NONCE=$(uuidgen | tr -d '-')
QUERY="page=1&size=3"
SIGN=$(printf "GET\n/open/v1/tickets\n$QUERY\n\n$TS\n$NONCE" | openssl dgst -sha256 -hmac "DemoSecret@2026" | awk '{print $2}')
OPEN_CODE=$(curl -s -o /dev/null -w "%{http_code}" "$BASE/open/v1/tickets?$QUERY" \
    -H "X-App-Key: demo-nebula-app" -H "X-Timestamp: $TS" -H "X-Nonce: $NONCE" -H "X-Sign: $SIGN")
check "签名调用(200)" $([ "$OPEN_CODE" = "200" ]; echo $?)

BAD_CODE=$(curl -s -o /dev/null -w "%{http_code}" "$BASE/open/v1/tickets" \
    -H "X-App-Key: demo-nebula-app" -H "X-Timestamp: $TS" -H "X-Nonce: bad" -H "X-Sign: bad")
check "错误签名被拒(401)" $([ "$BAD_CODE" = "401" ]; echo $?)

echo "==> 4. Agent SSE"
AGENT_OUT=$(curl -s -N -m 40 -X POST $BASE/api/agent/chat -H "Authorization: Bearer $WW_TOKEN" \
    -H 'Content-Type: application/json' -d '{"message":"查一下SLA概况"}' | grep -c "event: done")
check "Agent 对话完成(done 事件)" $([ "$AGENT_OUT" -ge 1 ]; echo $?)

echo ""
echo "结果: PASS=$PASS FAIL=$FAIL"
[ "$FAIL" -eq 0 ] || exit 1
