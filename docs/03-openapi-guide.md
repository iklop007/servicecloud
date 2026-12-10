# 开放平台接入指南

> 记录人: liuzc | 最后更新: 2026-12-09 | 接口版本: v1

## 1. 概览

开放平台允许企业将自己的系统与 ServiceCloud 工单能力对接。应用在控制台创建后获得
AppKey/AppSecret, 调用方按本指南对请求签名, 服务端校验通过后以应用所属租户身份执行。

- 接口基址: `https://{host}/open/v1`
- 在线文档: `https://{host}/open/docs`(Swagger UI)
- 密钥管理: AppSecret 服务端 AES 加密落库, 仅创建/重置时明文返回一次, 丢失只能重置

## 2. 签名算法

### 2.1 请求头

| 头 | 说明 |
|---|---|
| X-App-Key | 应用标识 |
| X-Timestamp | 毫秒时间戳, 与服务端时钟偏差不得超过 300s |
| X-Nonce | 随机串(UUID 去横线), 5 分钟内不可重复(防重放) |
| X-Sign | 签名, 见下 |

### 2.2 签名串

```
stringToSign = HTTP方法 + "\n"
             + 请求路径(含前缀, 如 /open/v1/tickets) + "\n"
             + 查询串(参数按 key 字典序, k=v 以 & 拼接; 无参数为空串) + "\n"
             + body SHA-256 十六进制(GET 为空串) + "\n"
             + X-Timestamp + "\n"
             + X-Nonce

X-Sign = hex(HMAC-SHA256(appSecret, stringToSign))
```

### 2.3 错误码

| code | 含义 |
|---|---|
| 32001 | 应用不存在 |
| 32002 | 应用被禁用 |
| 32003 | 签名校验失败 |
| 32004 | 时间戳过期(±300s 窗口外) |
| 32005 | nonce 重复(重放拦截) |
| 42900 | 触发限流(应用 QPS / 套餐配额) |

## 3. 示例

### curl(签名后)

```bash
APP_KEY=demo-nebula-app
APP_SECRET=DemoSecret@2026
TS=$(date +%s)000
NONCE=$(uuidgen | tr -d '-')
STRING="$METHOD\n$PATH\n$QUERY\n\n$TS\n$NONCE"   # GET 时 body hash 为空串
SIGN=$(printf "$STRING" | openssl dgst -sha256 -hmac "$APP_SECRET" | awk '{print $2}')
curl "https://{host}$PATH?$QUERY" \
  -H "X-App-Key: $APP_KEY" -H "X-Timestamp: $TS" -H "X-Nonce: $NONCE" -H "X-Sign: $SIGN"
```

可执行样例: `scripts/openapi-sign-demo.sh`

## 4. 接口清单(v1)

| 接口 | 说明 |
|---|---|
| GET /open/v1/tickets | 查询工单(status/keyword/page/size), 响应为对外裁剪视图 |
| GET /open/v1/ping | 连通性检查 |

二期规划: 工单创建/评论/状态回调(webhook + 事件签名)。

## 5. 安全说明

- 请勿将 AppSecret 写入前端代码或日志; 泄露后立即在控制台重置
- 时间戳窗口内同一 nonce 仅允许一次, 调用方需保证 nonce 随机性
- 服务端校验用常量时间比较(防时序侧信道), 见 common SignUtils.safeEquals
