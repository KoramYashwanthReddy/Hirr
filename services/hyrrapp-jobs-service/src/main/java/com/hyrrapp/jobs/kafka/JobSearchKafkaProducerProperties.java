package com.hyrrapp.jobs.kafka;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Enterprise Kafka Producer configuration properties for HUSP.
 */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "husp.kafka")
public class JobSearchKafkaProducerProperties {

    /**
     * Comma-separated list of Kafka broker URLs.
     */
    private String bootstrapServers = "localhost:9094";

    /**
     * Producer acknowledgement level: 'all' or '-1' ensures full in-sync replica durability.
     */
    private String acks = "all";

    /**
     * Enables exactly-once idempotence at the producer partition level.
     */
    private boolean enableIdempotence = true;

    /**
     * Number of retries when publishing to Kafka.
     */
    private int retries = Integer.MAX_VALUE;

    /**
     * Total delivery timeout for message send in milliseconds.
     */
    private int deliveryTimeoutMs = 120000;

    /**
     * Individual broker request timeout in milliseconds.
     */
    private int requestTimeoutMs = 30000;

    /**
     * Max in-flight requests per connection (must be <= 5 when idempotence is true).
     */
    private int maxInFlightRequests = 5;

    /**
     * Compression type for batching ('snappy', 'lz4', 'zstd', or 'none').
     */
    private String compressionType = "snappy";

    /**
     * Batch size in bytes.
     */
    private int batchSize = 16384;

    /**
     * Linger time in milliseconds to encourage batching.
     */
    private int lingerMs = 10;

    /**
     * Default partition count for dynamically provisioned topics.
     */
    private int defaultPartitions = 1;

    /**
     * Default replication factor for dynamically provisioned topics.
     */
    private short defaultReplicationFactor = 1;

    /** Provision topics only when a broker is part of the environment. */
    private boolean autoCreateTopics = true;

    /**
     * Maximum retry attempts before an outbox record is marked FAILED and forwarded to DLT.
     */
    private int maxPublishRetries = 5;

    /**
     * Security protocol for Kafka transport (PLAINTEXT, SSL, SASL_PLAINTEXT, SASL_SSL).
     */
    private String securityProtocol = "PLAINTEXT";

    /**
     * SASL mechanism when SASL_* protocol is active (e.g., SCRAM-SHA-512).
     */
    private String saslMechanism = "SCRAM-SHA-512";

    /**
     * Externalized SASL JAAS configuration string.
     */
    private String saslJaasConfig;

    /**
     * SSL truststore location for broker certificate verification.
     */
    private String sslTruststoreLocation;

    /**
     * SSL truststore password.
     */
    private String sslTruststorePassword;

    /**
     * SSL endpoint identification algorithm (defaults to 'https' for hostname verification).
     */
    private String sslEndpointIdentificationAlgorithm = "https";

    /**
     * Optional SSL keystore location for mutual TLS (mTLS).
     */
    private String sslKeystoreLocation;

    /**
     * Optional SSL keystore password.
     */
    private String sslKeystorePassword;

    /**
     * Optional SSL key password.
     */
    private String sslKeyPassword;

    public void applySecurityConfig(java.util.Map<String, Object> props) {
        if (securityProtocol != null && !securityProtocol.isBlank()
                && !"PLAINTEXT".equalsIgnoreCase(securityProtocol.trim())) {
            String normalizedProtocol = securityProtocol.trim();
            props.put("security.protocol", normalizedProtocol);
            if (normalizedProtocol.contains("SASL")) {
                if (saslMechanism != null && !saslMechanism.isBlank()) {
                    props.put("sasl.mechanism", saslMechanism.trim());
                }
                if (saslJaasConfig != null && !saslJaasConfig.isBlank()) {
                    props.put("sasl.jaas.config", saslJaasConfig);
                }
            }
            if (normalizedProtocol.contains("SSL")) {
                if (sslTruststoreLocation != null && !sslTruststoreLocation.isBlank()) {
                    props.put("ssl.truststore.location", sslTruststoreLocation.trim());
                }
                if (sslTruststorePassword != null) {
                    props.put("ssl.truststore.password", sslTruststorePassword);
                }
                if (sslEndpointIdentificationAlgorithm != null) {
                    props.put("ssl.endpoint.identification.algorithm", sslEndpointIdentificationAlgorithm.trim());
                }
                if (sslKeystoreLocation != null && !sslKeystoreLocation.isBlank()) {
                    props.put("ssl.keystore.location", sslKeystoreLocation.trim());
                    if (sslKeystorePassword != null) {
                        props.put("ssl.keystore.password", sslKeystorePassword);
                    }
                    if (sslKeyPassword != null) {
                        props.put("ssl.key.password", sslKeyPassword);
                    }
                }
            }
        }
    }
}

