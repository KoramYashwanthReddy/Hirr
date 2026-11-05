# MODULE 03: OPENSEARCH CLUSTER & CLIENT CONFIGURATION

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 03 — Search Infrastructure and Environment Configuration  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. OpenSearch Infrastructure Overview

HUSP utilizes **OpenSearch 2.13.0** as the primary distributed inverted index and full-text retrieval engine:
1. **Target Version**: OpenSearch `2.13.0` (Apache 2.0 licensed, enterprise-supported).
2. **Cluster Topology**: Single-node development cluster with production scale-out capability to multi-node primary/replica shards.
3. **Java Client**: Official OpenSearch Java Client `org.opensearch.client:opensearch-java:2.13.0` backed by Apache `httpclient5:5.3.1` and `jakarta.json:jakarta.json-api:2.1.3`.

---

## 2. Containerized Cluster Configuration

In `docker-compose.microservices.yml`:
```yaml
  opensearch-services:
    image: opensearchproject/opensearch:2.13.0
    container_name: hyrrapp-services-opensearch
    networks:
      - hyrrapp-ms-net
    ports:
      - "127.0.0.1:9200:9200"
      - "127.0.0.1:9600:9600"
    environment:
      discovery.type: single-node
      plugins.security.disabled: "true"
      OPENSEARCH_JAVA_OPTS: "-Xms512m -Xmx512m"
      bootstrap.memory_lock: "true"
      cluster.name: hyrrapp-search-cluster
    ulimits:
      memlock:
        soft: -1
        hard: -1
      nofile:
        soft: 65536
        hard: 65536
    volumes:
      - hyrrapp_services_osdata:/usr/share/opensearch/data
    healthcheck:
      test: ["CMD-SHELL", "curl -s http://localhost:9200/_cluster/health | grep -q '\"status\":\"green\"\\|\"status\":\"yellow\"'"]
      interval: 15s
      timeout: 10s
      retries: 5
      start_period: 30s
    restart: unless-stopped
```

### Key Settings:
- **`discovery.type: single-node`**: Disables quorum requirements for standalone local environments.
- **`plugins.security.disabled: "true"`**: Simplifies local container networking; production environments re-enable TLS certificates and RBAC via environment secrets.
- **`bootstrap.memory_lock: "true"`**: Prevents JVM memory swapping to disk, maximizing indexing throughput.
- **`OPENSEARCH_JAVA_OPTS: "-Xms512m -Xmx512m"`**: Sets JVM heap allocation to 512 MB for efficient developer workstation footprint.
- **Loopback Binding**: Bound strictly to `127.0.0.1:9200` to prevent unauthorized host network access.

---

## 3. Java Client Implementation Details

The `OpenSearchClient` is configured in `OpenSearchConfig.java`:
```java
@Bean
@ConditionalOnProperty(prefix = "hyrrapp.search.opensearch", name = "enabled", havingValue = "true")
public OpenSearchClient openSearchClient(OpenSearchProperties properties, ObjectMapper objectMapper) throws URISyntaxException {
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

    return new OpenSearchClient(builder.build());
}
```

### Features:
- **Jackson 2 Integration**: Shares Spring Boot's tuned `ObjectMapper` via `JacksonJsonpMapper`.
- **Configurable Timeouts**: Connect timeout default 3,000 ms; response timeout default 5,000 ms.
- **Optional Credentials**: Supports basic auth when `username` and `password` are injected.
- **Zero-Crash Inactive State**: Completely disabled unless `hyrrapp.search.opensearch.enabled=true`.

