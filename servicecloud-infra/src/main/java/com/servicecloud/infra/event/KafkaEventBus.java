package com.servicecloud.infra.event;

import com.servicecloud.common.util.JsonUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Kafka 事件总线(生产环境)
 * <p>
 * 积压治理说明:
 * - 发送侧: 幂等 + 重试, 分区 key 为业务主键, 保证同 key 有序
 * - 消费侧: 手动确认(enable-auto-commit=false) + 单分区顺序消费;
 *   积压时按分区动态扩容消费者实例(partition 数预留见 deploy/k8s)
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "servicecloud.eventbus.type", havingValue = "kafka")
public class KafkaEventBus implements EventBus {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final Map<String, List<Consumer<DomainEvent>>> listeners = new ConcurrentHashMap<>();

    @Override
    public void publish(DomainEvent event) {
        kafkaTemplate.send(event.getTopic(), event.getKey(), JsonUtils.toJson(event))
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("kafka send failed, topic={}, key={}", event.getTopic(), event.getKey(), ex);
                    }
                });
    }

    @Override
    public void subscribe(String topic, Consumer<DomainEvent> listener) {
        listeners.computeIfAbsent(topic, k -> new CopyOnWriteArrayList<>()).add(listener);
    }

    /**
     * 统一消费入口, 按 topic 路由到本地注册的订阅者;
     * 多服务部署时同一 topic 的消息各服务都会收到, 订阅方需保证消费幂等
     */
    @KafkaListener(topics = "#{'${servicecloud.eventbus.topics:servicecloud.ticket,servicecloud.workflow}'.split(',')}",
            groupId = "#{T(java.net.InetAddress).getLocalHost().getHostName()}")
    public void onMessage(String message) {
        DomainEvent event = JsonUtils.fromJson(message, DomainEvent.class);
        List<Consumer<DomainEvent>> topicListeners = listeners.get(event.getTopic());
        if (topicListeners == null) {
            return;
        }
        for (Consumer<DomainEvent> listener : topicListeners) {
            try {
                listener.accept(event);
            } catch (Exception e) {
                log.error("kafka listener error, topic={}, type={}", event.getTopic(), event.getType(), e);
            }
        }
    }
}
