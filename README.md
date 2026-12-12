# ServiceCloud 智服云 · 企业级智能服务中台

![Java](https://img.shields.io/badge/Java-17-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3-6DB33F?logo=springboot&logoColor=white)
![Spring Cloud](https://img.shields.io/badge/Spring%20Cloud-2023-6DB33F?logo=spring&logoColor=white)
![Go](https://img.shields.io/badge/Go-1.27-00ADD8?logo=go&logoColor=white)
![Vue](https://img.shields.io/badge/Vue-3.4-4FC08D?logo=vuedotjs&logoColor=white)
![MySQL](https://img.shields.io/badge/MySQL-8-4479A1?logo=mysql&logoColor=white)
![Redis](https://img.shields.io/badge/Redis-7-DC382D?logo=redis&logoColor=white)

面向企业客服/ITSM 场景的多租户 SaaS 平台：以工单管理为核心，覆盖服务请求、审批流转、SLA 保障、开放 API 与 AI 智能助手，帮助企业构建标准化的服务运营体系。

- **技术栈**: Java 17 + Spring Boot 3.3 + Spring Cloud + MyBatis-Plus + Redis + MySQL 8 / Go 1.27(接入网关) / Vue3 + Element Plus
- **当前版本**: 1.3.0-SNAPSHOT

## 项目亮点

| 领域 | 实现 |
|---|---|
| 多租户 | 共享库共享表 + `tenant_id` 行级隔离，SQL 拦截器自动改写；平台级/租户级表分治；套餐配额控制 |
| 统一身份 | JWT + RBAC，租户开通流程(角色自动绑定)，支持平台管理员跨租户视角切换 |
| 工单中心 | 状态机流转、SLA 巡检(Leader 选举调度)、MySQL/ES 检索抽象、热 Key 缓存 |
| 工作流引擎 | JSON DSL 流程定义，审批(含或签)、超时催办，与工单状态双向联动 |
| 开放平台 | AK/SK 签名鉴权(HMAC-SHA256)、时间戳 + Nonce 防重放、配额限流、调用审计 |
| AI 智能助手 | Agent 编排(多轮记忆 + 工具调用)、工具 SPI 插件化、SSE 流式输出、mock/Claude 双适配器 |
| 基础设施抽象 | 缓存(本地 Caffeine/Redis 双实现)/分布式锁/幂等/限流/事件总线/审计/Leader 选举，均可按 profile 切换实现 |
| 接入网关 | Go 实现：反向代理、WebSocket 推送 Hub、令牌桶限流、前端静态托管 |
| 工程化 | Flyway DDL 收敛至 iam、统一响应/异常体系、雪花 ID、生产/开发双 profile、K8s 编排、冒烟自检脚本 |

## 界面预览

<div align="center">
  <img src="docs/images/dashboard.png" width="49%" alt="工作台" />
  <img src="docs/images/tickets.png" width="49%" alt="工单中心" />
  <img src="docs/images/workflow.png" width="49%" alt="流程中心" />
  <img src="docs/images/open-platform.png" width="49%" alt="开放平台" />
  <img src="docs/images/assistant.png" width="49%" alt="智能助手" />
  <img src="docs/images/tenants.png" width="49%" alt="租户管理" />
</div>

## 快速启动

### 1. 依赖准备(本地开发)

- MySQL 8 本地实例, 执行 `scripts/mysql-init.sql` 初始化库与账号
- Redis 本地实例(默认 6379, 无密码)
- JDK 17 / Maven 3.8+ / Go 1.27+ / Node 18+

### 2. 启动

```bash
# 一键构建 + 启动全部服务(按依赖顺序), 日志在 data/logs/
./scripts/build.sh && ./scripts/start-local.sh

# 前端(二选一)
cd saas-web && npm install && npm run dev        # 开发模式: http://localhost:5173
npm run build                                    # 生产构建: 由 Go 网关托管, http://localhost:9090
```

停止: `./scripts/stop-all.sh`；冒烟自检: `./scripts/smoke-test.sh`

### 3. 演示账号

| 角色 | 账号 | 密码 | 说明 |
|---|---|---|---|
| 平台管理员 | admin | Admin@123 | 租户开通/套餐/全量视角, 可切换租户 |
| 租户管理员 | wangwei | Admin@123 | 星云科技(演示租户) |
| 服务主管 | zhangming | Admin@123 | 审批流审批人 |
| 客服坐席 | lina / chenjie | Admin@123 | 工单处理 |

开放平台演示应用: appKey `demo-nebula-app`, appSecret `DemoSecret@2026`(签名算法见 [docs/03-openapi-guide.md](docs/03-openapi-guide.md))

### 4. 端口

| 端口 | 服务 | 说明 |
|---|---|---|
| 9090 | gateway(Go) | 前端唯一入口: API 反代/WS 推送/静态托管 |
| 8081 | servicecloud-iam | 统一身份与租户 |
| 8082 | servicecloud-ticket | 工单中心 |
| 8083 | servicecloud-workflow | 工作流引擎 |
| 8084 | servicecloud-open | 开放平台 |
| 8085 | servicecloud-agent | AI 智能助手 |

## 架构

```mermaid
graph LR
    FE[管理端 Vue3] -->|HTTP/SSE/WS| GW[Go 接入网关 :9090]
    GW -->|反向代理| IAM[iam 身份租户]
    GW -->|反向代理| TICKET[ticket 工单]
    GW -->|反向代理| WF[workflow 流程]
    GW -->|反向代理| OPEN[open 开放平台]
    GW -->|反向代理| AGENT[agent 助手]
    TICKET -->|Feign 发起审批| WF
    WF -->|Feign 审批回调| TICKET
    AGENT -->|Feign 工具调用| TICKET
    OPEN -->|Feign 数据通道| TICKET
    WF/OPEN -->|Feign 审批人/配额| IAM
    TICKET/WF/AGENT -->|事件推送| GW
    IAM -.->|Flyway DDL| DB[(MySQL 共享库)]
    TICKET/WF/OPEN/AGENT --> DB
    ALL --> REDIS[(Redis)]
```

设计文档:
- [docs/01-architecture.md](docs/01-architecture.md) — 总体架构与关键设计决策(ADR)
- [docs/02-multi-tenant.md](docs/02-multi-tenant.md) — 多租户实现与演进路线
- [docs/03-openapi-guide.md](docs/03-openapi-guide.md) — 开放平台接入与签名算法
- [docs/04-ai-agent-roadmap.md](docs/04-ai-agent-roadmap.md) — AI Agent 现状与演进路线
- [docs/05-jvm-tuning.md](docs/05-jvm-tuning.md) — JVM 参数模板与调优记录
- [docs/06-incident-review.md](docs/06-incident-review.md) — 故障复盘两则

## 模块说明

```
servicecloud-common    通用基础: 统一响应/异常体系/雪花ID/SPI 加载器/JWT/签名工具
servicecloud-infra     基础设施: 多租户 SQL 拦截/缓存治理/分布式锁/幂等/限流/事件总线/审计/Leader 选举
servicecloud-iam       统一身份与租户: 登录鉴权/RBAC/租户开通/套餐配额/Flyway DDL 管理
servicecloud-ticket    工单中心: 状态机/SLA 巡检/检索抽象(MySQL|ES)/热Key缓存/事件推送
servicecloud-workflow  工作流引擎: JSON DSL 流程定义/审批(或签)/超时催办/工单联动
servicecloud-open      开放平台: 应用管理/AK-SK 签名鉴权/防重放/配额限流/调用审计
servicecloud-agent     AI 助手: Agent 编排/工具 SPI 插件/SSE 流式/LLM 双适配器(mock|claude)
gateway                Go 接入网关: 反向代理/WebSocket Hub/限流/静态托管
saas-web               Vue3 管理端
deploy/                docker-compose(基础设施) 与 K8s 部署编排
scripts/               构建/启停/冒烟自检/MySQL 初始化/开放平台签名示例
docs/                  架构与设计文档
```

## 更新日志

- **1.3.0** 智能助手 Agent(工具 SPI + SSE + Claude 适配器预留)、开放平台签名鉴权、Go 网关推送链路
- **1.2.0** 工作流引擎(DSL 审批流)、工单 SLA 巡检、多租户视角切换
- **1.1.0** 工单中心、审计日志、基础设施抽象(缓存/锁/事件)
- **1.0.0** 多租户框架、统一身份、套餐配额

## License

本项目为求职演示作品, 代码保留所有权利。演示账号、示例数据与密钥仅供本地学习体验使用, 请勿用于生产环境。
