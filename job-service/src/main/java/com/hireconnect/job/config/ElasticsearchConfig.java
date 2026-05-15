package com.hireconnect.job.config;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.json.jackson.JacksonJsonpMapper;
import co.elastic.clients.transport.rest_client.RestClientTransport;
import lombok.extern.slf4j.Slf4j;
import org.apache.http.HttpHost;
import org.elasticsearch.client.RestClient;
import org.elasticsearch.client.RestClientBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.elasticsearch.client.elc.ElasticsearchTemplate;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.repository.config.EnableElasticsearchRepositories;

import java.net.URI;
import java.time.Duration;

/**
 * Elasticsearch client configuration.
 *
 * <p>Key design decisions:
 * <ul>
 *   <li>Builds a custom {@link RestClient} with generous timeouts so that
 *       index-creation/mapping during repository bootstrap doesn't time out.</li>
 *   <li>Timeouts are read from YAML but can be overridden here as a safety net.</li>
 *   <li>Auto-index creation is <b>disabled</b> so that Spring Data Elasticsearch
 *       never blocks startup trying to PUT a mapping. Indices are created lazily
 *       by {@link JobIndexInitializer}.</li>
 * </ul>
 */
@Configuration
@EnableElasticsearchRepositories(basePackages = "com.hireconnect.job.repository")
@Slf4j
public class ElasticsearchConfig {

    @Value("${spring.elasticsearch.uris:http://localhost:9200}")
    private String elasticsearchUri;

    @Value("${spring.elasticsearch.connection-timeout:30s}")
    private Duration connectionTimeout;

    @Value("${spring.elasticsearch.socket-timeout:60s}")
    private Duration socketTimeout;

    /**
     * Low-level REST client with explicit timeouts.
     * This replaces the default auto-configured client that was created by
     * extending {@code ElasticsearchConfiguration} with no timeouts (5 s default).
     */
    @Bean
    public RestClient elasticsearchRestClient() {
        try {
            URI uri = URI.create(elasticsearchUri);
            String host = uri.getHost() != null ? uri.getHost() : "localhost";
            int port = uri.getPort() > 0 ? uri.getPort() : 9200;
            String scheme = uri.getScheme() != null ? uri.getScheme() : "http";

            RestClientBuilder builder = RestClient.builder(new HttpHost(host, port, scheme))
                    .setRequestConfigCallback(requestConfig -> requestConfig
                            .setConnectTimeout((int) connectionTimeout.toMillis())
                            .setSocketTimeout((int) socketTimeout.toMillis())
                    );

            log.info("Elasticsearch RestClient configured → {}://{}:{} (connect={}ms, socket={}ms)",
                    scheme, host, port, connectionTimeout.toMillis(), socketTimeout.toMillis());
            return builder.build();
        } catch (Exception ex) {
            log.error("Failed to build Elasticsearch RestClient: {}", ex.getMessage());
            throw ex;
        }
    }

    @Bean
    public ElasticsearchClient elasticsearchClient(RestClient restClient) {
        RestClientTransport transport = new RestClientTransport(restClient, new JacksonJsonpMapper());
        return new ElasticsearchClient(transport);
    }

    @Bean(name = {"elasticsearchTemplate", "elasticsearchOperations"})
    public ElasticsearchOperations elasticsearchOperations(ElasticsearchClient elasticsearchClient) {
        return new ElasticsearchTemplate(elasticsearchClient);
    }
}
