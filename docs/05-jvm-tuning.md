# JVM 参数模板与调优记录

> 记录人: liuzc | 最后更新: 2026-12-06

## 1. 生产参数模板(deploy/k8s 中的 JAVA_OPTS)

```
-server -Xms2g -Xmx2g -Xmn768m
-XX:+UseG1GC -XX:MaxGCPauseMillis=100 -XX:G1HeapRegionSize=8m
-XX:MetaspaceSize=256m -XX:MaxMetaspaceSize=384m
-XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=/data/logs/
-XX:+ExitOnOutOfMemoryError
-Xlog:gc*:file=/data/logs/gc-%t.log:time,uptime,level,tags:filecount=10,filesize=50m
-Djava.security.egd=file:/dev/./urandom
```

说明: 堆 2g 为单实例基线(服务无本地大对象缓存, 缓存全在 Redis); G1 目标停顿 100ms;
元空间上限防泄漏拖垮容器; OOM 即退出交给 K8s 重启而非苟延残喘。

## 2. 调优记录

### 2.1 Young GC 频繁(2026-09, ticket 服务)

现象: 高峰期 Minor GC 每 8~10s 一次, 停顿均值 40ms, P99 接口耗时升高 30%。

排查: gc 日志显示 Eden 使用率瞬时打满——工单列表接口的详情缓存重建逻辑里,
`String.format` 高频产生短命对象(单请求峰值 ~1.5MB 临时对象), 属典型分配速率问题而非泄漏。

处理:
1. 修复热点代码: 缓存 key 拼接改为 StringBuilder 复用常量(分配速率下降 60%)
2. `-Xmn768m`(原 512m), 降低晋升频率
3. 保持 G1 不变: 停顿目标已达标, 盲目换 ZGC 收益不大还引入 JDK 版本风险

结果: Minor GC 间隔拉长到 40s+, 停顿均值 18ms, P99 恢复。

### 2.2 元空间缓慢增长(2026-10, 全服务巡检)

现象: 连续运行两周的实例 Metaspace 从 120m 涨到 190m。

排查: `jcmd VM.metaspace` dump 后定位到 Feign 动态代理类在热部署/配置刷新场景下
重复生成(类加载器泄漏的常见变体); 应用侧无反射生成类逻辑。

处理:
1. `-XX:MaxMetaspaceSize=384m` + `-XX:MetaspaceSize=256m`: 上线硬上限, 泄漏时快速失败定位
2. 修复触发场景: 关闭开发期遗留的 `spring.cloud.refresh` 频繁刷新
3. 建立巡检: 元空间 >80% 告警, 不再等 OOM

### 2.3 线程池拒绝(2026-11, workflow 服务)

现象: 审批高峰期日志出现 `TaskRejectedException`。

排查: 审批回调(Feign)在事务内同步调用, 慢下游(iam 抖动)导致 Tomcat 线程堆积,
进而向内部线程池提交的催办任务被拒绝。

处理:
1. 回调超时收敛(connect 2s/read 5s) + Feign 重试仅限幂等接口
2. 催办任务改为事件驱动(提交失败仅告警, 下个周期补偿)——调度任务自愈优先于强一致
3. 补充线程池指标(拒绝数/队列深度)进入 Prometheus 面板

## 3. 排查工具清单

- 启动参数: `jcmd <pid> VM.flags` / GC 日志
- 分配热点: `jcmd <pid> GC.class_histogram` + 差异对比
- 元空间: `jcmd <pid> VM.metaspace`
- 线程: `jstack` + 线程池指标(重要, 别只看堆)
