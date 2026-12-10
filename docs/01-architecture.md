# 总体架构与关键设计决策

> 记录人: liuzc | 最后更新: 2026-12-10 | 适用版本: 1.3.0

## 1. 部署拓扑(本地开发)

```
浏览器 ──(HTTP/SSE/WS)──> Go 网关 :9090 ──反代──> iam:8081 / ticket:8082 / workflow:8083 / open:8084 / agent:8085
                              ▲                          │
                              └──── /internal/push ──────┘(业务事件 → WS 扇出)
服务间: OpenFeign + X-Internal-Token + X-Tenant-Id 透传
数据: MySQL 8(共享库, DDL 由 iam 的 Flyway 统一管理) + Redis 7
```

生产形态(见 deploy/): 各服务经 Nacos 注册发现, 事件总线切 Kafka, Leader 选举切 ZooKeeper,
工单检索切 ES, Agent 切 Claude API; 前端静态资源与网关同容器/同域名部署。

## 2. 关键设计决策(ADR)

### ADR-001 多租户方案: 共享库共享表 + tenant_id 行级隔离

- 一期中小客户共用实例, tenant_id 列 + MyBatis 拦截器自动注入, 业务代码零感知
- 平台管理员(TenantContext 为空)跳过注入实现全量视角, 可经 X-Tenant-Id 切换租户视角
- 大客户独立库/独立实例与 ShardingSphere 分片方案见 [02-multi-tenant.md](02-multi-tenant.md)
- 代价: 所有业务表必须带 tenant_id; 索引设计需前置 tenant_id 保证过滤性

### ADR-002 内部 RPC: Feign + HTTP(一期)

- 服务间调用频次低(审批/配额/数据通道), HTTP 直连可满足; 内部接口统一 /internal/** +
  共享令牌鉴权, 网关层不暴露该前缀
- 二期接入 Dubbo 3: 接口天然兼容(Feign 接口迁移为 Dubbo service), 注册中心 Nacos 已在依赖中
- 理由: 避免一期引入注册中心依赖, 降低部署复杂度; Dubbo 与 SPI 机制理解详见 common 的 SpiLoader

### ADR-003 数据库: 共享库 + DDL 收敛到 iam

- 一期服务拆库收益低(单库 < 50G), 共享库 + 表前缀隔离业务域
- 多服务各自跑 Flyway 会因共享 schema_history 互相校验失败(踩过坑),
  最终收敛为 iam 的 Flyway 统一管理全平台 DDL, 部署顺序上 iam 必须先行
- 拆库路径: 每服务从 iam migration 迁出对应 DDL 至独立库, 启用本服务 Flyway

### ADR-004 缓存架构: 本地(Caffeine)/Redis 双实现 + 读穿

- CacheService 抽象两套实现(servicecloud.cache.type), 本地 profile 用 Redis(生产同构)
- 统一处理穿透(空值短 TTL)/击穿(SingleFlight 互斥重建)/雪崩(TTL ±10% 抖动)
- 热Key: 固定窗口计数器检测 → 高频 key 提升至 JVM 本地 1s 前置缓存(HotKeyLocalCache)
- 演进: 跨节点热点需中间件(JD hotkey 类), 当前方案详见 infra/cache 包注释

### ADR-005 推送链路: 本地 HTTP 直推, 生产 Redis Pub/Sub

- 业务服务经 PushGatewayClient POST /internal/push 到 Go 网关, 网关按 channel 扇出 WS
- 本地直推避免引入 Kafka/Redis Stream; 生产网关订阅 Redis Pub/Sub, 业务侧只 publish
- 推送不保证必达: 失败降级为前端 30s 轮询兜底(网关不可用不阻塞业务主流程)

### ADR-006 分布式调度: Leader 选举

- SLA 巡检/审批催办为多实例部署的定时任务, 通过 Leader 选举保证单实例执行
- 生产 ZK(Curator InterProcessMutex, 会话断开自动释放), 无 ZK 环境降级数据库锁
- 任务设计上要求幂等: 租约超时可能导致重复执行, 业务侧需容忍

### ADR-007 ID 生成: 雪花(自定义纪元)

- 41bit 时间戳(纪元 2026-01-01) + 10bit workerId + 12bit 序列
- 时钟回拨 ≤3ms 自旋等待, >3ms 拒绝生成; workerId 单机按端口分配, K8s 按 StatefulSet 序号
- 前端 JS 精度: 全局 Jackson Long→String 序列化

### ADR-008 数据库拆分演进(规划)

1. 现状: 共享库(约 20 张表, 见 iam 的 Flyway)
2. 二期: 工单/流程独立库(业务量最大), 跨库查询改为服务调用
3. 三期: 大租户独立实例 + 租户路由; 分库分表经 ShardingSphere(表结构已按分片键设计)

## 3. 可靠性设计

- 服务间调用: Feign 错误解码还原业务码; 审批回调失败由对账任务补偿(见 workflow callbackBiz 注释)
- 事务一致性: 事件在事务提交后发布(EventPublisher.afterCommit), 订阅方读不到未提交数据
- 幂等: 写接口要求 Idempotency-Key(前端生成), 缓存占位 10s; 工单号按日自增保证唯一
- 降级: ES 检索失败自动回落 MySQL; iam 配额不可用使用默认值; 推送失败仅告警
