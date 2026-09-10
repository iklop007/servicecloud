package com.servicecloud.infra.event;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * 进程内事件总线(开发/测试环境), 生产环境切换 Kafka 见 {@link KafkaEventBus}
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "servicecloud.eventbus.type", havingValue = "local", matchIfMissing = true)
public class LocalEventBus implements EventBus {

    private final Map<String, List<Consumer<DomainEvent>>> listeners = new ConcurrentHashMap<>();
    private final ExecutorService executor = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "event-bus-worker");
        t.setDaemon(true);
        return t;
    });

    @Override
    public void publish(DomainEvent event) {
        List<Consumer<DomainEvent>> topicListeners = listeners.get(event.getTopic());
        if (topicListeners == null || topicListeners.isEmpty()) {
            return;
        }
        for (Consumer<DomainEvent> listener : topicListeners) {
            executor.submit(() -> {
                try {
                    listener.accept(event);
                } catch (Exception e) {
                    // 订阅方异常不影响主流程, 打印堆栈便于排查
                    log.error("event listener error, topic={}, type={}", event.getTopic(), event.getType(), e);
                }
            });
        }
    }

    @Override
    public void subscribe(String topic, Consumer<DomainEvent> listener) {
        listeners.computeIfAbsent(topic, k -> new CopyOnWriteArrayList<>()).add(listener);
    }
}
