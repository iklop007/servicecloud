package com.servicecloud.ticket.config;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.json.jackson.JacksonJsonpMapper;
import co.elastic.clients.transport.rest_client.RestClientTransport;
import org.apache.http.HttpHost;
import org.elasticsearch.client.RestClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * ES 客户端(生产, search.type=es 时启用)
 * 本地开发默认 search.type=mysql, 不创建连接, 避免无 ES 环境启动失败
 */
@Configuration
public class SearchConfig {

    @Bean(destroyMethod = "close")
    @ConditionalOnProperty(name = "servicecloud.search.type", havingValue = "es")
    public ElasticsearchClient esClient(@Value("${servicecloud.search.es-uris:http://127.0.0.1:9200}") String uris) {
        String[] nodes = uris.split(",");
        HttpHost[] hosts = new HttpHost[nodes.length];
        for (int i = 0; i < nodes.length; i++) {
            hosts[i] = HttpHost.create(nodes[i].trim());
        }
        RestClient restClient = RestClient.builder(hosts).build();
        return new ElasticsearchClient(new RestClientTransport(restClient, new JacksonJsonpMapper()));
    }
}
