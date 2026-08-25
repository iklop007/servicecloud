package com.servicecloud.common.id;

/**
 * 雪花算法 ID 生成器
 * <p>
 * 结构: 1bit 符号位 | 41bit 时间戳(自定义纪元, 可用约 69 年) | 10bit workerId | 12bit 序列号
 * <p>
 * 时钟回拨处理策略:
 * - 回拨 &lt;= 3ms: 自旋等待时钟追平(依赖 NTP 同步, 机房内回拨一般 1~2ms)
 * - 回拨 &gt; 3ms: 直接抛异常拒绝生成, 避免产生重复 ID 造成数据主键冲突
 * <p>
 * workerId 分配: 单机部署由部署脚本按端口分配, K8s 环境通过 StatefulSet 序号注入,
 * 详见 deploy/k8s/README.md
 */
public class SnowflakeIdGenerator {

    /** 自定义纪元: 2026-01-01 00:00:00, 压缩时间戳位数 */
    private static final long EPOCH = 1767225600000L;
    private static final long WORKER_BITS = 10L;
    private static final long SEQUENCE_BITS = 12L;
    private static final long MAX_WORKER_ID = ~(-1L << WORKER_BITS);
    private static final long SEQUENCE_MASK = ~(-1L << SEQUENCE_BITS);
    private static final long WORKER_SHIFT = SEQUENCE_BITS;
    private static final long TIMESTAMP_SHIFT = SEQUENCE_BITS + WORKER_BITS;
    private static final long MAX_BACKWARD_MS = 3L;

    private final long workerId;
    private long lastTimestamp = -1L;
    private long sequence = 0L;

    public SnowflakeIdGenerator(long workerId) {
        if (workerId < 0 || workerId > MAX_WORKER_ID) {
            throw new IllegalArgumentException("workerId must be in [0, " + MAX_WORKER_ID + "]");
        }
        this.workerId = workerId;
    }

    public synchronized long nextId() {
        long timestamp = System.currentTimeMillis();

        if (timestamp < lastTimestamp) {
            long offset = lastTimestamp - timestamp;
            if (offset <= MAX_BACKWARD_MS) {
                try {
                    Thread.sleep(offset << 1);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                timestamp = System.currentTimeMillis();
                if (timestamp < lastTimestamp) {
                    throw new IllegalStateException(
                            "clock moved backwards " + offset + "ms, refuse to generate id");
                }
            } else {
                throw new IllegalStateException(
                        "clock moved backwards " + offset + "ms(>" + MAX_BACKWARD_MS + "), refuse to generate id");
            }
        }

        if (timestamp == lastTimestamp) {
            sequence = (sequence + 1) & SEQUENCE_MASK;
            // 同一毫秒序列号耗尽, 自旋到下一毫秒
            if (sequence == 0) {
                timestamp = tilNextMillis(lastTimestamp);
            }
        } else {
            sequence = 0L;
        }

        lastTimestamp = timestamp;
        return ((timestamp - EPOCH) << TIMESTAMP_SHIFT) | (workerId << WORKER_SHIFT) | sequence;
    }

    private long tilNextMillis(long last) {
        long ts = System.currentTimeMillis();
        while (ts <= last) {
            ts = System.currentTimeMillis();
        }
        return ts;
    }
}
