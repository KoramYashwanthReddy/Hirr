package com.hyrrapp.search.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.apache.hc.client5.http.auth.AuthScope;
import org.apache.hc.client5.http.auth.UsernamePasswordCredentials;
import org.apache.hc.client5.http.impl.auth.BasicCredentialsProvider;
import org.apache.hc.core5.http.HttpHost;
import org.opensearch.client.json.jackson.JacksonJsonpMapper;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.transport.httpclient5.ApacheHttpClient5Transport;
import org.opensearch.client.transport.httpclient5.ApacheHttpClient5TransportBuilder;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.URISyntaxException;
import java.util.concurrent.TimeUnit;

@Slf4j
@Configuration
@EnableConfigurationProperties(OpenSearchProperties.class)
public class OpenSearchConfig {

    @Bean
    @ConditionalOnProperty(prefix = "hyrrapp.search.opensearch", name = "enabled", havingValue = "true")
    public OpenSearchClient openSearchClient(OpenSearchProperties properties, ObjectMapper objectMapper) throws URISyntaxException {
        log.info("Initializing OpenSearch Java 2.x Client connecting to: {}", properties.getHosts());

        HttpHost host = HttpHost.create(properties.getHosts());
        ApacheHttpClient5TransportBuilder builder = ApacheHttpClient5TransportBuilder.builder(host);

        builder.setMapper(new JacksonJsonpMapper(objectMapper));

        builder.setRequestConfigCallback(requestConfigBuilder -> requestConfigBuilder
                .setConnectTimeout(properties.getConnectionTimeoutMs(), TimeUnit.MILLISECONDS)
                .setResponseTimeout(properties.getSocketTimeoutMs(), TimeUnit.MILLISECONDS)
        );

        if (properties.getUsername() != null && !properties.getUsername().isBlank()) {
            BasicCredentialsProvider credentialsProvider = new BasicCredentialsProvider();
            credentialsProvider.setCredentials(
                    new AuthScope(host),
                    new UsernamePasswordCredentials(
                            properties.getUsername(),
                            properties.getPassword() != null ? properties.getPassword().toCharArray() : new char[0]
                    )
            );
            builder.setHttpClientConfigCallback(httpClientBuilder ->
                    httpClientBuilder.setDefaultCredentialsProvider(credentialsProvider)
            );
        }

        ApacheHttpClient5Transport transport = builder.build();
        return new OpenSearchClient(transport);
    }
}
