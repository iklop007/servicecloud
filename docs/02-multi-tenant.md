# 多租户设计与演进路线

> 记录人: liuzc | 最后更新: 2026-12-08

## 1. 方案选型

| 方案 | 隔离性 | 成本 | 适用 |
|---|---|---|---|
| 独立实例 | 最强 | 最高 | 头部客户/合规要求 |
| 共享实例独立库 | 强 | 中 | 中大客户 |
| **共享库共享表 + tenant_id**(当前) | 中 | 最低 | 一期中小客户 |

当前为共享表 + 行级隔离, 大客户独立库为二期能力(见 3.演进路线)。

## 2. 实现机制

### 2.1 租户上下文

- `TenantContext`(ThreadLocal)在请求入口由 `TenantContextInterceptor` 写入:
  - 租户用户: 取 JWT 的 tenantId, **忽略** X-Tenant-Id 请求头(防越权)
  - 平台管理员: 默认平台视角(全量), 携带 X-Tenant-Id 可切换租户视角
  - 内部调用: 信任 X-Tenant-Id(入口已由 InternalApiInterceptor 校验共享令牌)
- 异步线程池经 TaskDecorator 透传(InfraConfig.contextExecutor), 避免 ThreadLocal 丢失

### 2.2 SQL 层隔离(核心)

`TenantLineSkipInterceptor` 继承 MyBatis-Plus 的 TenantLineInnerInterceptor:

- SELECT/UPDATE/DELETE 自动追加 `AND tenant_id = ?`, 业务代码不手写租户条件, 从根上杜绝漏写
- INSERT 自动注入 tenant_id 列
- 平台视角(TenantContext 为空)整体跳过注入

**踩坑记录**: MP 3.5.7 对 `getTenantId()` 返回 null 无跳过处理, 会拼出
`tenant_id = null` 导致平台管理员查询恒空(登录即踩), 通过子类化跳过解决;
3.5.9+ 的 jsqlparser 模块提供 NullValue 后此类可移除。

**注意**: 拦截器不回填实体字段, 依赖实体 tenantId 的后续逻辑(push/事件)需显式赋值。

### 2.3 平台级表

- `sys_tenant`(租户自身)、`sys_leader_lock`(选举锁)无租户语义, ignoreTable 排除
- 登录接口按账号全局唯一查询, 不走租户过滤(登录时上下文尚未建立)

### 2.4 配额

- 套餐(FREE/PRO/ULTIMATE)定义资源上限, 租户行存配额 JSON
- 用户数在 iam 创建时校验; API QPS 在 open 服务按应用令牌桶 + 套餐配额双重限流

## 3. 演进路线

1. **共享表(当前)**: 单库 <50G, 中小客户共租
2. **大客户独立库**: sys_tenant 增加 datasource 路由字段, 经 ShardingSphere 的
   混合分片(按 tenant_id 值路由), 应用层无感
3. **单元化(远期)**: 按地域/行业拆实例, 租户路由表 + 全局索引服务
4. **数据归档**: 工单表按年分区(MySQL 8), 历史归档到数仓

## 4. 验证要点(面试可演示)

1. wangwei 登录: 只能看到星云科技数据(用户/工单/审计全部过滤)
2. admin 登录: 默认全量, 切换租户后视角收缩
3. 手动构造 X-Tenant-Id 的越权请求(租户用户携带他人租户头): 被强制使用 JWT 租户
4. SQL 日志: 观察租户条件自动注入
