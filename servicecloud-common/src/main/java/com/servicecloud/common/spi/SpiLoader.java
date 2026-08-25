package com.servicecloud.common.spi;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 轻量级 SPI 加载器
 * <p>
 * 借鉴 Dubbo ExtensionLoader 的思路: 实现类通过 JDK ServiceLoader 机制
 * (META-INF/services 声明) + {@link Spi} 注解声明扩展名, 运行时按名字加载。
 * <p>
 * 与 Dubbo 的区别: Dubbo 支持 @Adaptive 自动生成代理类, 这里只保留按名加载的
 * 核心能力, 满足插件化场景(Agent 工具、节点执行器等)即可, 不引入 Dubbo 依赖。
 */
public final class SpiLoader {

    private static final Map<Class<?>, Map<String, Object>> CACHE = new ConcurrentHashMap<>();

    private SpiLoader() {
    }

    @SuppressWarnings("unchecked")
    public static <T> T load(Class<T> type, String name) {
        Map<String, Object> impls = loadAll0(type);
        T impl = (T) impls.get(name);
        if (impl == null) {
            throw new IllegalArgumentException(
                    "no spi implementation for " + type.getName() + " with name: " + name);
        }
        return impl;
    }

    public static <T> List<T> loadAll(Class<T> type) {
        return loadAll0(type).values().stream()
                .map(type::cast)
                .toList();
    }

    @SuppressWarnings("unchecked")
    private static <T> Map<String, Object> loadAll0(Class<T> type) {
        Map<String, Object> existing = CACHE.get(type);
        if (existing != null) {
            return existing;
        }
        Map<String, Object> map = new ConcurrentHashMap<>();
        for (T impl : ServiceLoader.load(type)) {
            Spi spi = impl.getClass().getAnnotation(Spi.class);
            if (spi == null) {
                throw new IllegalStateException(
                        "spi implementation must be annotated with @Spi: " + impl.getClass().getName());
            }
            if (map.putIfAbsent(spi.value(), impl) != null) {
                throw new IllegalStateException("duplicate spi name: " + spi.value());
            }
        }
        Map<String, Object> raced = CACHE.putIfAbsent(type, map);
        return raced != null ? raced : map;
    }

    public static <T> List<T> loadAllSorted(Class<T> type) {
        return loadAll(type).stream()
                .sorted(Comparator.comparing(o -> o.getClass().getAnnotation(Spi.class).value()))
                .toList();
    }
}
