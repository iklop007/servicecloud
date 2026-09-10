package com.servicecloud.infra.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@Data
@ConfigurationProperties(prefix = "servicecloud")
public class InfraProperties {

    /** 雪花 ID workerId, 各服务部署时分配, 见 deploy/README.md */
    private long workerId = 1;

    private Security security = new Security();
    private Cache cache = new Cache();
    private Lock lock = new Lock();
    private EventBus eventBus = new EventBus();
    private Zk zk = new Zk();
    private Push push = new Push();

    @Data
    public static class Security {
        /** JWT 签名密钥, 与 Go 网关共享 */
        private String jwtSecret = "";
        private long jwtExpireHours = 168;
        /** 服务间内部调用令牌 */
        private String internalToken = "";
        /** 免登录路径前缀 */
        private List<String> whitelist = new ArrayList<>();
    }

    @Data
    public static class Cache {
        /** redis | local */
        private String type = "redis";
        private String redisAddress = "redis://127.0.0.1:6379";
        private int redisDatabase = 0;
    }

    @Data
    public static class Lock {
        /** redis | local */
        private String type = "redis";
    }

    @Data
    public static class EventBus {
        /** local | kafka */
        private String type = "local";
    }

    @Data
    public static class Zk {
        /** 是否启用 ZooKeeper Leader 选举(生产), 关闭时降级为数据库选举 */
        private boolean enabled = false;
        private String address = "127.0.0.1:2181";
    }

    @Data
    public static class Push {
        /** Go 接入网关地址, 用于实时推送(本地模式走 HTTP 直推, 生产走 Redis Pub/Sub) */
        private String url = "http://127.0.0.1:9090";
        private boolean enabled = true;
        private int connectTimeoutMs = 2000;
        private int readTimeoutMs = 2000;
    }
}
