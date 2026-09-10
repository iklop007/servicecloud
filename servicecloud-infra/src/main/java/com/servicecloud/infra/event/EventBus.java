package com.servicecloud.infra.event;

import java.util.function.Consumer;

/**
 * 事件总线抽象: local(进程内异步, 开发) / kafka(生产)
 */
public interface EventBus {

    void publish(DomainEvent event);

    void subscribe(String topic, Consumer<DomainEvent> listener);
}
