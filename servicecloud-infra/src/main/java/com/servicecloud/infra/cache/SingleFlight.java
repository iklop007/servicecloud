package com.servicecloud.infra.cache;

import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * 单飞: 同一 key 的并发加载合并为一次实际执行, 其余线程等待结果
 * (Go singleflight 的 Java 实现, 用于缓存击穿防护)
 */
public final class SingleFlight {

    private static final ConcurrentHashMap<String, Job<Object>> FLIGHTS = new ConcurrentHashMap<>();

    private SingleFlight() {
    }

    @SuppressWarnings("unchecked")
    public static <T> T execute(String key, Supplier<T> fn) {
        Job<T> job = (Job<T>) (Object) FLIGHTS.computeIfAbsent(key, k -> new Job<>());
        boolean owner = job.started.compareAndSet(false, true);
        if (owner) {
            try {
                job.value = fn.get();
            } catch (Throwable t) {
                job.error = t;
            } finally {
                job.done = true;
                FLIGHTS.remove(key);
                synchronized (job) {
                    job.notifyAll();
                }
            }
        }
        synchronized (job) {
            while (!job.done) {
                try {
                    job.wait();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("singleflight wait interrupted", e);
                }
            }
        }
        if (job.error != null) {
            if (job.error instanceof RuntimeException re) {
                throw re;
            }
            throw new IllegalStateException(job.error);
        }
        return job.value;
    }

    private static final class Job<T> {
        final java.util.concurrent.atomic.AtomicBoolean started = new java.util.concurrent.atomic.AtomicBoolean(false);
        volatile boolean done;
        T value;
        Throwable error;
    }
}
