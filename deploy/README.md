# 部署说明

## 环境矩阵

| 环境 | 基础设施 | 配置 profile |
|---|---|---|
| 本地开发 | 宿主机 MySQL/Redis(brew services) | local(默认) |
| 测试 | docker-compose 基础设施编排 | prod |

## 生产 profile 切换要点(application-prod.yml)

- 数据源/Redis/ZK/Kafka 地址经环境变量注入(见 servicecloud-config ConfigMap 样例)
- `servicecloud.zk.enabled=true`: SLA 巡检/催办调度 Leader 选举切换 ZK
- `servicecloud.eventbus.type=kafka`: 事件总线切换 Kafka
- `servicecloud.search.type=es`: 工单检索切换 ES
- `servicecloud.agent.llm.type=claude`: 智能助手切换 Claude API
- Nacos 服务发现开启(`spring.cloud.nacos.discovery.enabled=true`),
  Feign 客户端 url 留空走注册发现

## 发布顺序约束

1. **iam 先行**(Flyway DDL 管理者, 其他服务依赖其迁移)
2. 其余服务无顺序要求, 但 ticket/workflow 建议先于 agent/open
3. 网关最后(承接流量), 发布期间前端降级为轮询模式(推送不可用不影响主流程)

## K8s 要点

- workerId: 雪花 ID 的 worker 段, 多副本必须唯一——StatefulSet 序号或 Deployment 名哈希
- 滚动策略 maxUnavailable=0, 发布零中断
- 优雅停机: Spring Boot graceful shutdown 已开启, terminationGracePeriodSeconds 建议 30s
