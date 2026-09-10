package com.servicecloud.infra.cache;

import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;

/**
 * 热 Key 检测器(固定窗口版)
 * <p>
 * 原理: 单机内统计每个 key 的访问频次, 1 秒窗口内超过阈值判定为热 key,
 * 由业务侧(如工单分类列表)将热 key 提升到本地前置缓存, 减少 Redis/DB 压力。
 * <p>
 * 局限: 单机窗口统计, 无法发现跨节点热点; 生产演进方向见 docs/01-architecture.md
 * (多级缓存 + 热点发现中间件的方案对比)
 */
@Component
public class HotKeyDetector {

    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();
    private volatile int threshold = 100;

    public void setThreshold(int threshold) {
        this.threshold = threshold;
    }

    /** 记录一次访问, 返回该 key 是否已变热 */
    public boolean record(String key) {
        long second = System.currentTimeMillis() / 1000;
        Window w = windows.computeIfAbsent(key, k -> new Window(second, 0));
        synchronized (w) {
            if (w.second != second) {
                w.second = second;
                w.count = 0;
            }
            return ++w.count >= threshold;
        }
    }

    private static final class Window {
        long second;
        long count;

        Window(long second, long count) {
            this.second = second;
            this.count = count;
        }
    }
}
