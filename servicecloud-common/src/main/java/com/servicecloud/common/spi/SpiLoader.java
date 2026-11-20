package com.servicecloud.common.spi;

import java.util.ArrayList;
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

    /**
     * 只做类发现, 不实例化(供 Spring 容器场景使用):
     * ServiceLoader 的迭代器在 next() 时就会实例化, 且要求无参构造, 而需要依赖注入的
     * 实现类(如 Agent 工具)无法满足; 因此直接解析 META-INF/services 文件拿类名,
     * 再由 Spring 按类型解析实例(与 Dubbo 的 Spring ExtensionFactory 同思路)
     */
    @SuppressWarnings("unchecked")
    public static <T> List<Class<? extends T>> loadAllClasses(Class<T> type) {
        try {
            String resource = "META-INF/services/" + type.getName();
            List<Class<? extends T>> classes = new ArrayList<>();
            var resources = type.getClassLoader().getResources(resource);
            while (resources.hasMoreElements()) {
                try (var reader = new java.io.BufferedReader(
                        new java.io.InputStreamReader(resources.nextElement().openStream(),
                                java.nio.charset.StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        line = line.trim();
                        if (line.isEmpty() || line.startsWith("#")) {
                            continue;
                        }
                        classes.add((Class<? extends T>) Class.forName(line, false, type.getClassLoader()));
                    }
                }
            }
            classes.sort(Comparator.comparing(c -> c.getAnnotation(Spi.class).value()));
            return classes;
        } catch (java.io.IOException | ClassNotFoundException e) {
            throw new IllegalStateException("load spi classes failed: " + type.getName(), e);
        }
    }
}
