#!/bin/bash
# 开放平台签名调用示例(算法见 docs/03-openapi-guide.md)
# 用法: ./scripts/openapi-sign-demo.sh [status] [keyword]
set -e
APP_KEY=${APP_KEY:-demo-nebula-app}
APP_SECRET=${APP_SECRET:-DemoSecret@2026}
BASE=${BASE:-http://127.0.0.1:9090}
METHOD=GET
PATH_URI=/open/v1/tickets
QUERY="page=1&size=5"
[ -n "$1" ] && QUERY="${QUERY}&status=$1"
[ -n "$2" ] && QUERY="${QUERY}&keyword=$2"

TS=$(date +%s)000
NONCE=$(uuidgen | tr -d '-')
SIGN=$(printf "${METHOD}\n${PATH_URI}\n${QUERY}\n\n${TS}\n${NONCE}" \
    | openssl dgst -sha256 -hmac "$APP_SECRET" | awk '{print $2}')

curl -s "${BASE}${PATH_URI}?${QUERY}" \
    -H "X-App-Key: $APP_KEY" -H "X-Timestamp: $TS" -H "X-Nonce: $NONCE" -H "X-Sign: $SIGN"
echo
