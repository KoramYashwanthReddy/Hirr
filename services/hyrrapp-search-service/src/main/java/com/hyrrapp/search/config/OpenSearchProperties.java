package com.hyrrapp.search.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "hyrrapp.search.opensearch")
public class OpenSearchProperties {

    /**
     * Whether OpenSearch full-text cluster integration is active.
     * When false (default for local development and unit tests), the system
     * transparently uses LocalProjectionSearchEngine with zero external dependencies.
     */
    private boolean enabled = false;

    /**
     * OpenSearch cluster endpoints (e.g., http://localhost:9200 or http://opensearch-services:9200).
     */
    private String hosts = "http://localhost:9200";

    /**
     * Connection timeout in milliseconds for HTTP client connection establishment.
     */
    private int connectionTimeoutMs = 3000;

    /**
     * Socket / response timeout in milliseconds for index and search queries.
     */
    private int socketTimeoutMs = 5000;

    /**
     * Maximum total pooled HTTP connections.
     */
    private int maxConnections = 50;

    /**
     * Maximum pooled HTTP connections per route.
     */
    private int maxConnectionsPerRoute = 25;

    /**
     * Optional basic authentication username.
     */
    private String username;

    /**
     * Optional basic authentication password.
     */
    private String password;

    /**
     * Whether TLS / HTTPS is required.
     */
    private boolean tlsEnabled = false;
}

