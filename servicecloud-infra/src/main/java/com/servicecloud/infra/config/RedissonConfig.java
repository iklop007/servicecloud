package com.servicecloud.infra.config;

import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Redisson 客户端, 缓存与分布式锁共用(生产默认开启)
 */
@Configuration
public class RedissonConfig {

    @Bean(destroyMethod = "shutdown")
    @ConditionalOnProperty(name = "servicecloud.cache.type", havingValue = "redis", matchIfMissing = true)
    public RedissonClient redissonClient(InfraProperties props) {
        Config config = new Config();
        config.useSingleServer()
                .setAddress(props.getCache().getRedisAddress())
                .setDatabase(props.getCache().getRedisDatabase())
                // 命令失败重试, 避免偶发网络抖动直接抛错
                .setRetryAttempts(3)
                .setRetryInterval(200)
                .setTimeout(3000)
                .setConnectTimeout(3000);
        return Redisson.create(config);
    }
}
